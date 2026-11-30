import { Injectable, Logger } from '@nestjs/common';
import * as crypto from 'crypto';
import { DatabaseService } from '../database/database.service';

@Injectable()
export class LibraryService {
  private readonly logger = new Logger(LibraryService.name);

  constructor(private readonly databaseService: DatabaseService) {}

  private emailToUuid(email: string): string {
    const hash = crypto.createHash('md5').update(email || 'default@email.com').digest('hex');
    return `${hash.substring(0,8)}-${hash.substring(8,12)}-${hash.substring(12,16)}-${hash.substring(16,20)}-${hash.substring(20,32)}`;
  }

  async getFiles(userEmail: string) {
    try {
      if (!userEmail) return [];
      const userId = this.emailToUuid(userEmail);
      const res = await this.databaseService.query(
        `SELECT id, user_id as "userId", folder_id as "folderId", file_name as "name", file_type as "fileType", file_size as "fileSize", file_name as "fileUrl", object_key as "storageKey", created_at as "createdAt"
         FROM library_files
         WHERE user_id = $1
         ORDER BY created_at DESC`,
        [userId]
      );
      return res.rows.map(r => ({
        ...r,
        fileSize: `${Math.round(Number(r.fileSize || 1024) / 1024)} KB`
      }));
    } catch (err: any) {
      this.logger.error(`Erro ao buscar arquivos da biblioteca no Neon: ${err.message}`);
      return [];
    }
  }

  async uploadFile(userEmail: string, name: string, fileType: string, fileSize: string, fileBase64: string, folderId?: string, badgeText?: string) {
    try {
      const userId = this.emailToUuid(userEmail);
      const sizeBytes = 2048;
      const objectKey = `library/${userEmail}/${Date.now()}_${name}`;
      const res = await this.databaseService.query(
        `INSERT INTO library_files (user_id, folder_id, file_name, file_type, file_size, object_key)
         VALUES ($1, $2, $3, $4, $5, $6)
         RETURNING id, file_name as "name", file_type as "fileType", file_size as "fileSize", object_key as "storageKey", created_at as "createdAt"`,
        [userId, folderId || null, name, fileType, sizeBytes, objectKey]
      );
      return {
        ...res.rows[0],
        fileUrl: fileBase64.startsWith('data:') ? fileBase64 : `data:image/jpeg;base64,${fileBase64}`,
        size: `${Math.round(sizeBytes / 1024)} KB`
      };
    } catch (err: any) {
      this.logger.error(`Erro ao fazer upload na biblioteca no Neon: ${err.message}`);
      return null;
    }
  }

  async deleteFile(id: string) {
    try {
      await this.databaseService.query(`DELETE FROM library_files WHERE id = $1`, [id]);
      return { success: true };
    } catch (err: any) {
      this.logger.error(`Erro ao excluir arquivo no Neon: ${err.message}`);
      return { success: false, message: err.message };
    }
  }
}
