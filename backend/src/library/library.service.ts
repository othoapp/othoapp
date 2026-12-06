import { Injectable, Logger } from '@nestjs/common';
import * as crypto from 'crypto';
import { S3Client, PutObjectCommand, DeleteObjectCommand } from '@aws-sdk/client-s3';
import { DatabaseService } from '../database/database.service';

@Injectable()
export class LibraryService {
  private readonly logger = new Logger(LibraryService.name);

  constructor(private readonly databaseService: DatabaseService) {}

  private emailToUuid(email: string): string {
    const hash = crypto.createHash('md5').update(email || 'default@email.com').digest('hex');
    return `${hash.substring(0,8)}-${hash.substring(8,12)}-${hash.substring(12,16)}-${hash.substring(16,20)}-${hash.substring(20,32)}`;
  }

  private getS3Client(): { s3: S3Client; bucketName: string } | null {
    const bucketName = process.env.AWS_S3_BUCKET_NAME || process.env.AWS_BUCKET_NAME || process.env.S3_BUCKET_NAME || '';
    const accessKeyId = process.env.AWS_ACCESS_KEY_ID || process.env.AWS_KEY_ID || process.env.S3_ACCESS_KEY_ID || '';
    const secretAccessKey = process.env.AWS_SECRET_ACCESS_KEY || process.env.AWS_SECRET_KEY || process.env.S3_SECRET_ACCESS_KEY || '';
    const region = process.env.AWS_REGION || process.env.AWS_DEFAULT_REGION || 'us-east-1';
    const endpoint = process.env.AWS_S3_ENDPOINT || process.env.S3_ENDPOINT || undefined;

    if (!bucketName || !accessKeyId || !secretAccessKey) {
      return null;
    }

    const s3 = new S3Client({
      region,
      credentials: {
        accessKeyId,
        secretAccessKey,
      },
      ...(endpoint ? { endpoint, forcePathStyle: true } : {}),
    });

    return { s3, bucketName };
  }

  private formatBytes(bytes: number): string {
    if (!bytes || bytes <= 0) return '0 B';
    if (bytes >= 1024 * 1024) {
      return `${(bytes / (1024 * 1024)).toFixed(1)} MB`;
    }
    return `${Math.round(bytes / 1024)} KB`;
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

  async getFiles(userEmail: string) {
    try {
      if (!userEmail) return [];
      const userId = this.emailToUuid(userEmail);

      await this.databaseService.query(`
        CREATE TABLE IF NOT EXISTS library_files (
          id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
          user_id VARCHAR(255) NOT NULL,
          folder_id VARCHAR(255),
          file_name VARCHAR(255) NOT NULL,
          file_type VARCHAR(100) NOT NULL,
          file_size BIGINT DEFAULT 0,
          file_url TEXT,
          object_key TEXT,
          badge_text VARCHAR(100),
          created_at TIMESTAMP WITH TIME ZONE DEFAULT NOW()
        );
      `);

      const res = await this.databaseService.query(
        `SELECT id, user_id as "userId", folder_id as "folderId", file_name as "name", file_type as "fileType", file_size as "fileSize", file_url as "fileUrl", object_key as "storageKey", badge_text as "badgeText", created_at as "createdAt"
         FROM library_files
         WHERE user_id = $1
         ORDER BY created_at DESC`,
        [userId]
      );

      return res.rows.map(r => ({
        ...r,
        fileSize: this.formatBytes(Number(r.fileSize || 0))
      }));
    } catch (err: any) {
      this.logger.error(`Erro ao buscar arquivos da biblioteca no Neon: ${err.message}`);
      return [];
    }
  }

  async uploadFile(userEmail: string, name: string, fileType: string, fileSize: string, fileBase64: string, folderId?: string, badgeText?: string) {
    try {
      const userId = this.emailToUuid(userEmail);
      const rawB64 = fileBase64 && fileBase64.includes(',') ? fileBase64.split(',')[1] : (fileBase64 || '');
      const cleanBase64 = rawB64.replace(/[^A-Za-z0-9+/=]/g, '');
      const buffer = Buffer.from(cleanBase64, 'base64');
      const sizeBytes = buffer.length > 0 ? buffer.length : 2048;

      const safeEmail = userEmail.replace(/[^a-zA-Z0-9]/g, '_');
      const safeName = name.replace(/[^a-zA-Z0-9._-]/g, '_');
      const objectKey = `library/${safeEmail}/${Date.now()}_${safeName}`;

      let fileUrl = fileBase64.startsWith('data:') ? fileBase64 : `data:image/jpeg;base64,${fileBase64}`;

      const s3Config = this.getS3Client();
      if (s3Config) {
        try {
          const mimeType = this.getMimeType(fileType, name);
          await s3Config.s3.send(
            new PutObjectCommand({
              Bucket: s3Config.bucketName,
              Key: objectKey,
              Body: buffer,
              ContentType: mimeType,
            })
          );

          const region = process.env.AWS_REGION || 'us-east-1';
          fileUrl = process.env.AWS_S3_PUBLIC_URL
            ? `${process.env.AWS_S3_PUBLIC_URL}/${objectKey}`
            : `https://${s3Config.bucketName}.s3.${region}.amazonaws.com/${objectKey}`;

          this.logger.log(`Arquivo enviado para AWS S3 (${s3Config.bucketName}): ${objectKey}`);
        } catch (s3Err: any) {
          this.logger.error(`Erro no upload AWS S3: ${s3Err.message}`);
        }
      }

      await this.databaseService.query(`
        CREATE TABLE IF NOT EXISTS library_files (
          id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
          user_id VARCHAR(255) NOT NULL,
          folder_id VARCHAR(255),
          file_name VARCHAR(255) NOT NULL,
          file_type VARCHAR(100) NOT NULL,
          file_size BIGINT DEFAULT 0,
          file_url TEXT,
          object_key TEXT,
          badge_text VARCHAR(100),
          created_at TIMESTAMP WITH TIME ZONE DEFAULT NOW()
        );
      `);

      const res = await this.databaseService.query(
        `INSERT INTO library_files (user_id, folder_id, file_name, file_type, file_size, file_url, object_key, badge_text)
         VALUES ($1, $2, $3, $4, $5, $6, $7, $8)
         RETURNING id, file_name as "name", file_type as "fileType", file_size as "fileSize", file_url as "fileUrl", object_key as "storageKey", badge_text as "badgeText", created_at as "createdAt"`,
        [userId, folderId || null, name, fileType, sizeBytes, fileUrl, objectKey, badgeText || null]
      );

      const row = res.rows[0];
      return {
        ...row,
        fileUrl: row.fileUrl || fileUrl,
        fileSize: this.formatBytes(sizeBytes)
      };
    } catch (err: any) {
      this.logger.error(`Erro ao fazer upload na biblioteca no Neon: ${err.message}`);
      return null;
    }
  }

  async deleteFile(id: string) {
    try {
      await this.databaseService.query(`
        CREATE TABLE IF NOT EXISTS library_files (
          id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
          user_id VARCHAR(255) NOT NULL,
          folder_id VARCHAR(255),
          file_name VARCHAR(255) NOT NULL,
          file_type VARCHAR(100) NOT NULL,
          file_size BIGINT DEFAULT 0,
          file_url TEXT,
          object_key TEXT,
          badge_text VARCHAR(100),
          created_at TIMESTAMP WITH TIME ZONE DEFAULT NOW()
        );
      `);

      const res = await this.databaseService.query(
        `SELECT object_key FROM library_files WHERE id = $1`,
        [id]
      );
      if (res.rows.length > 0) {
        const objectKey = res.rows[0].object_key;
        if (objectKey) {
          const s3Config = this.getS3Client();
          if (s3Config) {
            try {
              await s3Config.s3.send(
                new DeleteObjectCommand({
                  Bucket: s3Config.bucketName,
                  Key: objectKey,
                })
              );
              this.logger.log(`Arquivo removido do AWS S3 (${s3Config.bucketName}): ${objectKey}`);
            } catch (s3Err: any) {
              this.logger.error(`Erro ao remover do S3: ${s3Err.message}`);
            }
          }
        }
      }

      await this.databaseService.query(`DELETE FROM library_files WHERE id = $1`, [id]);
      return { success: true };
    } catch (err: any) {
      this.logger.error(`Erro ao excluir arquivo no Neon: ${err.message}`);
      return { success: false, message: err.message };
    }
  }
}
