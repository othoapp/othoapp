import { Injectable, Logger } from '@nestjs/common';
import { DatabaseService } from '../database/database.service';

@Injectable()
export class LibraryService {
  private readonly logger = new Logger(LibraryService.name);

  constructor(private readonly databaseService: DatabaseService) {}

  async getFiles(userEmail: string) {
    try {
      if (!userEmail) return [];
      const res = await this.databaseService.query(
        `SELECT id, user_email as "userEmail", folder_id as "folderId", name, file_type as "fileType", file_size as "fileSize", file_url as "fileUrl", storage_key as "storageKey", badge_text as "badgeText", created_at as "createdAt"
         FROM library_files
         WHERE user_email = $1
         ORDER BY created_at DESC`,
        [userEmail]
      );
      return res.rows;
    } catch (err: any) {
      this.logger.error(`Erro ao buscar arquivos da biblioteca no Neon: ${err.message}`);
      return [];
    }
  }

  async uploadFile(userEmail: string, name: string, fileType: string, fileSize: string, fileBase64: string, folderId?: string, badgeText?: string) {
    try {
      const fileUrl = fileBase64.startsWith('data:') ? fileBase64 : `data:image/jpeg;base64,${fileBase64}`;
      const res = await this.databaseService.query(
        `INSERT INTO library_files (user_email, folder_id, name, file_type, file_size, file_url, badge_text)
         VALUES ($1, $2, $3, $4, $5, $6, $7)
         RETURNING id, user_email as "userEmail", folder_id as "folderId", name, file_type as "fileType", file_size as "fileSize", file_url as "fileUrl", badge_text as "badgeText", created_at as "createdAt"`,
        [userEmail, folderId || null, name, fileType, fileSize, fileUrl, badgeText || null]
      );
      this.logger.log(`Arquivo "${name}" salvo com sucesso na biblioteca do Neon PostgreSQL.`);
      return res.rows[0];
    } catch (err: any) {
      this.logger.error(`Erro ao fazer upload na biblioteca no Neon: ${err.message}`);
      return null;
    }
  }

  async deleteFile(id: string) {
    try {
      await this.databaseService.query(`DELETE FROM library_files WHERE id = $1`, [id]);
      this.logger.log(`Arquivo ${id} excluído da biblioteca no Neon PostgreSQL.`);
      return { success: true };
    } catch (err: any) {
      this.logger.error(`Erro ao excluir arquivo no Neon: ${err.message}`);
      return { success: false, message: err.message };
    }
  }
}
