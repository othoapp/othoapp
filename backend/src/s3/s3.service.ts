import { Injectable, Logger } from '@nestjs/common';
import { S3Client, PutObjectCommand, DeleteObjectCommand, HeadObjectCommand } from '@aws-sdk/client-s3';
import { getSignedUrl } from '@aws-sdk/s3-request-presigner';
import { GetObjectCommand } from '@aws-sdk/client-s3';

@Injectable()
export class S3StorageService {
  private readonly logger = new Logger(S3StorageService.name);
  private s3Client: S3Client | null = null;
  private bucketName: string = 'otho-storage';

  constructor() {
    this.initClient();
  }

  private initClient() {
    try {
      const accessKeyId = (process.env.R2_ACCESS_KEY_ID || process.env.AWS_ACCESS_KEY_ID || '').trim();
      const secretAccessKey = (process.env.R2_SECRET_ACCESS_KEY || process.env.AWS_SECRET_ACCESS_KEY || '').trim();
      const r2AccountId = (process.env.R2_ACCOUNT_ID || '').trim();
      let endpointEnv = (process.env.R2_ENDPOINT || process.env.AWS_S3_ENDPOINT || '').trim();

      let endpoint = '';
      if (r2AccountId) {
        endpoint = `https://${r2AccountId}.r2.cloudflarestorage.com`;
      } else if (endpointEnv) {
        endpoint = endpointEnv.replace(/\/+$/, '');
        if (endpoint.includes('.r2.cloudflarestorage.com')) {
          endpoint = endpoint.split('.r2.cloudflarestorage.com')[0] + '.r2.cloudflarestorage.com';
        }
      }

      const envBucket = (process.env.R2_BUCKET_NAME || process.env.AWS_S3_BUCKET_NAME || 'otho-storage').trim();
      this.bucketName = envBucket || 'otho-storage';

      if (!accessKeyId || !secretAccessKey || !endpoint) {
        this.logger.error(
          `CRITICAL: Cloudflare R2 credentials or Endpoint missing in Render env vars. ` +
          `HasAccessKey: ${!!accessKeyId}, HasSecretKey: ${!!secretAccessKey}, HasEndpoint: ${!!endpoint}`
        );
        this.s3Client = null;
        return;
      }

      this.s3Client = new S3Client({
        region: 'auto',
        credentials: {
          accessKeyId,
          secretAccessKey,
        },
        endpoint,
        forcePathStyle: true,
        requestChecksumCalculation: 'WHEN_REQUIRED',
        responseChecksumValidation: 'WHEN_REQUIRED',
      });

      this.logger.log(`Cloudflare R2 S3Client initialized successfully -> Bucket: "${this.bucketName}", Endpoint: "${endpoint}"`);
    } catch (err: any) {
      this.logger.error(`Critical error in S3StorageService initClient: ${err.message}`, err.stack);
      this.s3Client = null;
    }
  }

  public getBucketName(): string {
    return this.bucketName;
  }

  private ensureClient() {
    if (!this.s3Client) {
      this.initClient();
    }
    if (!this.s3Client) {
      throw new Error('S3Client não inicializado. Verifique se as variáveis R2_ACCOUNT_ID, R2_ACCESS_KEY_ID e R2_SECRET_ACCESS_KEY estão configuradas corretamente no Render.');
    }
  }

  private cleanObjectKey(key: string): string {
    if (!key) return '';
    let clean = key.trim();
    if (clean.includes('.r2.cloudflarestorage.com/')) {
      clean = clean.split('.r2.cloudflarestorage.com/')[1];
    } else if (clean.includes('.r2.dev/')) {
      clean = clean.split('.r2.dev/')[1];
    } else if (clean.startsWith('http://') || clean.startsWith('https://')) {
      const parts = clean.split('/');
      if (parts.length > 3) {
        clean = parts.slice(3).join('/');
      }
    }
    return clean.replace(/^\/+/, '');
  }

  public async uploadBuffer(buffer: Buffer, objectKey: string, contentType: string = 'application/octet-stream'): Promise<string> {
    this.ensureClient();

    if (!buffer || buffer.length === 0) {
      throw new Error('Upload buffer is empty or invalid.');
    }

    const cleanBucket = (this.bucketName || 'otho-storage').trim();
    const cleanKey = this.cleanObjectKey(objectKey);
    const type = (contentType || 'application/octet-stream').trim();

    if (!cleanBucket || !cleanKey) {
      throw new Error('Invalid bucket or objectKey for R2 upload.');
    }

    this.logger.log(`Uploading to Cloudflare R2 -> Bucket: "${cleanBucket}", Key: "${cleanKey}", ContentType: "${type}", Size: ${buffer.length} bytes`);

    await this.s3Client!.send(
      new PutObjectCommand({
        Bucket: cleanBucket,
        Key: cleanKey,
        Body: buffer,
        ContentType: type,
      })
    );

    const publicUrlBase = (process.env.R2_PUBLIC_URL || '').trim();
    const fileUrl = publicUrlBase ? `${publicUrlBase.replace(/\/+$/, '')}/${cleanKey}` : `https://${cleanBucket}.r2.cloudflarestorage.com/${cleanKey}`;

    this.logger.log(`Cloudflare R2 upload successful. File URL: ${fileUrl}`);
    return fileUrl;
  }

  public async uploadBase64(base64Data: string, folder: string, fileName: string): Promise<string> {
    if (!base64Data) {
      throw new Error('Base64 data is empty.');
    }

    if (base64Data.startsWith('http://') || base64Data.startsWith('https://')) {
      return base64Data;
    }

    const rawB64 = base64Data.includes(',') ? base64Data.split(',')[1] : base64Data;
    const cleanBase64 = rawB64.replace(/[^A-Za-z0-9+/=]/g, '');

    if (cleanBase64.length < 10) {
      throw new Error('Invalid base64 string length.');
    }

    const buffer = Buffer.from(cleanBase64, 'base64');
    if (buffer.length === 0) {
      throw new Error('Generated buffer from base64 is empty.');
    }

    const safeFolder = (folder || 'general').replace(/[^a-zA-Z0-9_/]/g, '_');
    const safeName = (fileName || `file_${Date.now()}`).replace(/[^a-zA-Z0-9._-]/g, '_');
    const objectKey = `${safeFolder}/${Date.now()}_${safeName}`;

    let contentType = 'application/octet-stream';
    if (base64Data.startsWith('data:image/png')) contentType = 'image/png';
    else if (base64Data.startsWith('data:image/webp')) contentType = 'image/webp';
    else if (base64Data.startsWith('data:application/pdf')) contentType = 'application/pdf';
    else if (base64Data.startsWith('data:image/')) contentType = 'image/jpeg';
    else if (safeName.endsWith('.png')) contentType = 'image/png';
    else if (safeName.endsWith('.pdf')) contentType = 'application/pdf';
    else if (safeName.endsWith('.jpg') || safeName.endsWith('.jpeg')) contentType = 'image/jpeg';
    else if (safeName.endsWith('.docx')) contentType = 'application/vnd.openxmlformats-officedocument.wordprocessingml.document';
    else if (safeName.endsWith('.xlsx')) contentType = 'application/vnd.openxmlformats-officedocument.spreadsheetml.sheet';

    return await this.uploadBuffer(buffer, objectKey, contentType);
  }

  public async deleteObject(objectKey: string): Promise<boolean> {
    this.ensureClient();
    const cleanKey = this.cleanObjectKey(objectKey);
    if (!cleanKey) return false;

    try {
      this.logger.log(`Deleting object from Cloudflare R2 -> Bucket: "${this.bucketName}", Key: "${cleanKey}"`);
      await this.s3Client!.send(
        new DeleteObjectCommand({
          Bucket: (this.bucketName || 'otho-storage').trim(),
          Key: cleanKey,
        })
      );
      this.logger.log(`Object successfully deleted from Cloudflare R2: ${cleanKey}`);
      return true;
    } catch (err: any) {
      this.logger.error(`Error deleting object from Cloudflare R2 (${objectKey}): code=${err.name || err.Code}, message=${err.message}`);
      return false;
    }
  }

  public async objectExists(objectKey: string): Promise<boolean> {
    this.ensureClient();
    const cleanKey = this.cleanObjectKey(objectKey);
    if (!cleanKey) return false;
    try {
      await this.s3Client!.send(
        new HeadObjectCommand({
          Bucket: (this.bucketName || 'otho-storage').trim(),
          Key: cleanKey,
        })
      );
      return true;
    } catch (e) {
      return false;
    }
  }

  public async getObjectSize(objectKey: string): Promise<number | null> {
    this.ensureClient();
    const cleanKey = this.cleanObjectKey(objectKey);
    if (!cleanKey) return null;
    try {
      const head = await this.s3Client!.send(
        new HeadObjectCommand({
          Bucket: (this.bucketName || 'otho-storage').trim(),
          Key: cleanKey,
        })
      );
      return head.ContentLength ?? null;
    } catch (e) {
      return null;
    }
  }

  public async getSignedUrlForObject(objectKey: string, expiresInSeconds: number = 3600): Promise<string | null> {
    this.ensureClient();
    const cleanKey = this.cleanObjectKey(objectKey);
    if (!cleanKey) return null;
    try {
      const command = new GetObjectCommand({
        Bucket: (this.bucketName || 'otho-storage').trim(),
        Key: cleanKey,
      });
      const url = await getSignedUrl(this.s3Client!, command, { expiresIn: expiresInSeconds });
      return url;
    } catch (err: any) {
      this.logger.error(`Error generating signed URL for (${objectKey}): ${err.message}`);
      return null;
    }
  }
}
