import { Injectable, Logger } from '@nestjs/common';
import * as crypto from 'crypto';
import { DatabaseService } from '../database/database.service';
import { S3StorageService } from '../s3/s3.service';

@Injectable()
export class LibraryService {
  private readonly logger = new Logger(LibraryService.name);

  constructor(
    private readonly databaseService: DatabaseService,
    private readonly s3StorageService: S3StorageService,
  ) {}

  private emailToUuid(email: string): string {
    const hash = crypto.createHash('md5').update(email || 'default@email.com').digest('hex');
    return `${hash.substring(0,8)}-${hash.substring(8,12)}-${hash.substring(12,16)}-${hash.substring(16,20)}-${hash.substring(20,32)}`;
  }

  private formatBytes(bytes: number): string {
    if (!bytes || bytes <= 0) return '0 B';
    const k = 1000;
    const sizes = ['B', 'KB', 'MB', 'GB', 'TB'];
    const i = Math.floor(Math.log(bytes) / Math.log(k));
    if (i === 0) return `${bytes} B`;
    const val = (bytes / Math.pow(k, i)).toFixed(2).replace('.', ',');
    return `${val} ${sizes[i]}`;
  }

  private getMimeType(fileType: string, fileName: string): string {
    const parts = (fileName || '').split('.');
    const ext = parts.length > 1 ? parts.pop()?.toLowerCase() : '';
    if (ext === 'png') return 'image/png';
    if (ext === 'jpg' || ext === 'jpeg') return 'image/jpeg';
    if (ext === 'webp') return 'image/webp';
    if (ext === 'pdf') return 'application/pdf';
    if (ext === 'xlsx' || ext === 'xls') return 'application/vnd.openxmlformats-officedocument.spreadsheetml.sheet';
    if (ext === 'pptx' || ext === 'ppt') return 'application/vnd.openxmlformats-officedocument.presentationml.presentation';
    if (fileType?.toUpperCase() === 'IMAGE') return 'image/png';
    return 'application/octet-stream';
  }

  private async ensureTableMigrated() {
    try {
      await this.databaseService.query(`
        CREATE TABLE IF NOT EXISTS library_files (
          id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
          user_id VARCHAR(255) NOT NULL,
          folder_id VARCHAR(255),
          file_name VARCHAR(255) NOT NULL,
          file_type VARCHAR(100) NOT NULL,
          file_size BIGINT DEFAULT 0,
          file_url TEXT NOT NULL,
          object_key TEXT NOT NULL,
          badge_text VARCHAR(100),
          created_at TIMESTAMP WITH TIME ZONE DEFAULT NOW()
        );
      `);
      await this.databaseService.query(`
        CREATE TABLE IF NOT EXISTS library_deleted_files (
          id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
          user_id VARCHAR(255) NOT NULL,
          file_id VARCHAR(255),
          object_key TEXT,
          file_url TEXT,
          deleted_at TIMESTAMP WITH TIME ZONE DEFAULT NOW()
        );
      `);
      await this.databaseService.query(`ALTER TABLE library_files ADD COLUMN IF NOT EXISTS file_url TEXT;`);
      await this.databaseService.query(`ALTER TABLE library_files ADD COLUMN IF NOT EXISTS object_key TEXT;`);
      await this.databaseService.query(`ALTER TABLE library_files ADD COLUMN IF NOT EXISTS folder_id VARCHAR(255);`);
      await this.databaseService.query(`ALTER TABLE library_files ADD COLUMN IF NOT EXISTS badge_text VARCHAR(100);`);
      await this.databaseService.query(`ALTER TABLE library_files ADD COLUMN IF NOT EXISTS file_size BIGINT DEFAULT 0;`);
      await this.databaseService.query(`ALTER TABLE library_files ADD COLUMN IF NOT EXISTS file_type VARCHAR(100);`);
      await this.databaseService.query(`ALTER TABLE library_files ADD COLUMN IF NOT EXISTS file_name VARCHAR(255);`);
    } catch (e: any) {
      this.logger.error(`Erro na migração da tabela library_files: ${e.message}`);
    }
  }

  async getFiles(userEmail: string) {
    try {
      if (!userEmail) return [];
      const userId = this.emailToUuid(userEmail);

      await this.ensureTableMigrated();

      // Aggressively delete any auto-generated ghost Imagem_ or chat_image records from library_files
      await this.databaseService.query(
        `DELETE FROM library_files WHERE user_id = $1 AND (file_name LIKE 'Imagem_%' OR file_name LIKE 'chat_image_%' OR file_name LIKE 'Asset_%')`,
        [userId]
      ).catch(() => {});

      // Clean up duplicate rows in database aggressively
      await this.databaseService.query(
        `DELETE FROM library_files
         WHERE id NOT IN (
           SELECT MAX(id)
           FROM library_files
           WHERE user_id = $1
           GROUP BY COALESCE(object_key, file_name || file_size::text)
         ) AND user_id = $1`,
        [userId]
      ).catch(() => {});

      const res = await this.databaseService.query(
        `SELECT id, user_id as "userId", folder_id as "folderId", file_name as "name", file_type as "fileType", file_size as "fileSize", file_url as "fileUrl", object_key as "storageKey", badge_text as "badgeText", created_at as "createdAt"
         FROM library_files
         WHERE user_id = $1
           AND id::text NOT IN (SELECT COALESCE(file_id, '') FROM library_deleted_files WHERE user_id = $1)
           AND object_key NOT IN (SELECT COALESCE(object_key, '') FROM library_deleted_files WHERE user_id = $1)
           AND file_url NOT IN (SELECT COALESCE(file_url, '') FROM library_deleted_files WHERE user_id = $1)
         ORDER BY created_at DESC`,
        [userId]
      );

      const files = [];
      for (const r of res.rows) {
        let displayUrl = r.fileUrl;
        const objectKey = r.storageKey;
        let realBytes = Number(r.fileSize || 0);

        if (objectKey) {
          try {
            const r2Size = await this.s3StorageService.getObjectSize(objectKey);
            if (r2Size !== null && r2Size > 0) {
              realBytes = r2Size;
              if (r2Size !== Number(r.fileSize || 0)) {
                await this.databaseService.query(
                  `UPDATE library_files SET file_size = $1 WHERE id = $2`,
                  [r2Size, r.id]
                );
              }
            }
          } catch (_e) {}

          if (!r.fileUrl || r.fileUrl.includes('.r2.cloudflarestorage.com')) {
            try {
              const signed = await this.s3StorageService.getSignedUrlForObject(objectKey, 86400);
              if (signed) {
                displayUrl = signed;
              }
            } catch (_e) {}
          }
        }

        files.push({
          ...r,
          rawBytes: realBytes,
          fileUrl: displayUrl || r.fileUrl,
          fileSize: this.formatBytes(realBytes)
        });
      }

      return files;
    } catch (err: any) {
      this.logger.error(`Erro ao buscar arquivos da biblioteca no Neon: ${err.message}`);
      return [];
    }
  }

  async uploadFile(userEmail: string, name: string, fileType: string, fileSize: string, fileBase64: string, folderId?: string, badgeText?: string) {
    if (!userEmail || !fileBase64) {
      throw new Error('userEmail and fileBase64 are required for library upload.');
    }

    const userId = this.emailToUuid(userEmail);

    if (fileBase64.startsWith('http://') || fileBase64.startsWith('https://')) {
      throw new Error('Direct HTTP URLs cannot be uploaded without binary data.');
    }

    const rawB64 = fileBase64.includes(',') ? fileBase64.split(',')[1] : fileBase64;
    const cleanBase64 = rawB64.replace(/[^A-Za-z0-9+/=]/g, '');

    if (cleanBase64.length < 10) {
      throw new Error('Invalid base64 data for upload.');
    }

    const buffer = Buffer.from(cleanBase64, 'base64');
    if (buffer.length === 0) {
      throw new Error('Decoded file buffer is empty.');
    }

    const safeEmail = userEmail.replace(/[^a-zA-Z0-9]/g, '_');
    const safeName = (name || `file_${Date.now()}`).replace(/[^a-zA-Z0-9._-]/g, '_');
    const objectKey = `library/${safeEmail}/${Date.now()}_${safeName}`;
    const mimeType = this.getMimeType(fileType, name);

    // 1. Upload to Cloudflare R2 FIRST
    const s3Url = await this.s3StorageService.uploadBuffer(buffer, objectKey, mimeType);
    if (!s3Url || s3Url.startsWith('data:')) {
      throw new Error('Failed to upload file to Cloudflare R2 storage.');
    }

    await this.ensureTableMigrated();

    let displayUrl = s3Url;
    try {
      const signed = await this.s3StorageService.getSignedUrlForObject(objectKey, 86400);
      if (signed) {
        displayUrl = signed;
      }
    } catch (_e) {}

    // 2. Save metadata in Neon PostgreSQL with REAL buffer length in bytes
    const res = await this.databaseService.query(
      `INSERT INTO library_files (user_id, folder_id, file_name, file_type, file_size, file_url, object_key, badge_text)
       VALUES ($1, $2, $3, $4, $5, $6, $7, $8)
       RETURNING id, file_name as "name", file_type as "fileType", file_size as "fileSize", file_url as "fileUrl", object_key as "storageKey", badge_text as "badgeText", created_at as "createdAt"`,
      [userId, folderId || null, name, fileType, buffer.length, s3Url, objectKey, badgeText || null]
    );

    const row = res.rows[0];
    this.logger.log(`File successfully uploaded and recorded in Neon: ${row.name} (Key: ${objectKey}, Size: ${buffer.length} bytes)`);
    return {
      ...row,
      fileUrl: displayUrl,
      fileSize: this.formatBytes(buffer.length)
    };
  }

  async deleteFile(id: string) {
    return this.deleteFileAdvanced(id);
  }

  async deleteFileAdvanced(identifier: string, userEmail?: string) {
    try {
      await this.ensureTableMigrated();
      if (!identifier) return { success: false };

      const decodedId = decodeURIComponent(identifier);
      let extractedKey = '';
      if (decodedId.includes('.r2.cloudflarestorage.com/')) {
        extractedKey = decodedId.split('.r2.cloudflarestorage.com/')[1].split('?')[0];
      } else if (decodedId.includes('.r2.dev/')) {
        extractedKey = decodedId.split('.r2.dev/')[1].split('?')[0];
      } else if (decodedId.startsWith('http://') || decodedId.startsWith('https://')) {
        const parts = decodedId.split('/');
        if (parts.length > 3) {
          extractedKey = parts.slice(3).join('/').split('?')[0];
        }
      } else {
        extractedKey = decodedId;
      }

      let queryStr = `SELECT id, object_key, user_id, file_size, file_url, file_name FROM library_files WHERE id::text = $1 OR object_key = $1 OR file_url = $1 OR file_name = $1 OR object_key = $2 OR file_url = $2 OR file_name = $2`;
      let queryParams: any[] = [decodedId, extractedKey];

      if (userEmail) {
        const userId = this.emailToUuid(userEmail);
        queryStr = `SELECT id, object_key, user_id, file_size, file_url, file_name FROM library_files WHERE (id::text = $1 OR object_key = $1 OR file_url = $1 OR file_name = $1 OR object_key = $2 OR file_url = $2 OR file_name = $2) AND user_id = $3`;
        queryParams.push(userId);
      }

      const res = await this.databaseService.query(queryStr, queryParams);

      const keysToDelete = new Set<string>();
      if (extractedKey) keysToDelete.add(extractedKey);

      let targetUserId: string | null = userEmail ? this.emailToUuid(userEmail) : null;
      let targetFileSize: number = 0;

      for (const row of res.rows) {
        if (row.object_key) {
          keysToDelete.add(row.object_key);
        }
        if (row.file_url) {
          const rowKey = this.s3StorageService['cleanObjectKey'](row.file_url);
          if (rowKey) keysToDelete.add(rowKey);
        }
        if (row.user_id) targetUserId = row.user_id;
        if (row.file_size) targetFileSize = Number(row.file_size);

        // Record tombstones for all matched records
        await this.databaseService.query(
          `INSERT INTO library_deleted_files (user_id, file_id, object_key, file_url)
           VALUES ($1, $2, $3, $4)`,
          [row.user_id || targetUserId || 'default', String(row.id), row.object_key || null, row.file_url || null]
        ).catch(() => {});
      }

      // Also tombstone the requested identifier and extracted key
      if (targetUserId) {
        await this.databaseService.query(
          `INSERT INTO library_deleted_files (user_id, file_id, object_key, file_url)
           VALUES ($1, $2, $3, $4)`,
          [targetUserId, decodedId, extractedKey || null, decodedId.startsWith('http') ? decodedId : null]
        ).catch(() => {});
      }

      // If a document of a specific size was deleted, check for and delete orphaned Imagem_ records with the exact same size
      if (targetUserId && targetFileSize > 0) {
        const orphanRes = await this.databaseService.query(
          `SELECT id, object_key, file_url FROM library_files WHERE user_id = $1 AND file_size = $2 AND file_name LIKE 'Imagem_%'`,
          [targetUserId, targetFileSize]
        ).catch(() => ({ rows: [] }));

        for (const orphan of orphanRes.rows) {
          if (orphan.object_key) keysToDelete.add(orphan.object_key);
          await this.databaseService.query(
            `INSERT INTO library_deleted_files (user_id, file_id, object_key, file_url)
             VALUES ($1, $2, $3, $4)`,
          [targetUserId, String(orphan.id), orphan.object_key || null, orphan.file_url || null]
        ).catch(() => {});
        }

        await this.databaseService.query(
          `DELETE FROM library_files WHERE user_id = $1 AND file_size = $2 AND file_name LIKE 'Imagem_%'`,
          [targetUserId, targetFileSize]
        ).catch(() => {});
      }

      for (const key of keysToDelete) {
        if (key) {
          await this.s3StorageService.deleteObject(key).catch(() => {});
        }
      }

      let deleteStr = `DELETE FROM library_files WHERE id::text = $1 OR object_key = $1 OR file_url = $1 OR file_name = $1 OR object_key = $2 OR file_url = $2 OR file_name = $2`;
      let deleteParams: any[] = [decodedId, extractedKey];
      if (userEmail) {
        const userId = this.emailToUuid(userEmail);
        deleteStr = `DELETE FROM library_files WHERE (id::text = $1 OR object_key = $1 OR file_url = $1 OR file_name = $1 OR object_key = $2 OR file_url = $2 OR file_name = $2) AND user_id = $3`;
        deleteParams.push(userId);
      }

      await this.databaseService.query(deleteStr, deleteParams);

      await this.databaseService.query(
        `UPDATE chat_messages SET image_url = NULL, file_url = NULL, file_name = NULL, file_type = NULL, file_size = NULL
         WHERE image_url = $1 OR file_url = $1 OR image_url = $2 OR file_url = $2`,
        [decodedId, extractedKey]
      ).catch(() => {});

      return { success: true };
    } catch (err: any) {
      this.logger.error(`Erro ao excluir arquivo no Neon: ${err.message}`);
      return { success: false, message: err.message };
    }
  }
}
