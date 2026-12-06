import { Injectable, Logger } from '@nestjs/common';
import { S3Client, PutObjectCommand, DeleteObjectCommand } from '@aws-sdk/client-s3';

@Injectable()
export class S3StorageService {
  private readonly logger = new Logger(S3StorageService.name);
  private s3Client: S3Client | null = null;
  private bucketName: string = '';

  constructor() {
    this.initClient();
  }

  private initClient() {
    const bucketName = (process.env.AWS_S3_BUCKET_NAME || process.env.AWS_BUCKET_NAME || process.env.S3_BUCKET_NAME || '').trim();
    const accessKeyId = (process.env.AWS_ACCESS_KEY_ID || process.env.AWS_KEY_ID || process.env.S3_ACCESS_KEY_ID || '').trim();
    const secretAccessKey = (process.env.AWS_SECRET_ACCESS_KEY || process.env.AWS_SECRET_KEY || process.env.S3_SECRET_ACCESS_KEY || '').trim();
    const region = (process.env.AWS_REGION || process.env.AWS_DEFAULT_REGION || 'us-east-1').trim();
    const endpoint = (process.env.AWS_S3_ENDPOINT || process.env.S3_ENDPOINT || '').trim() || undefined;

    if (!bucketName || !accessKeyId || !secretAccessKey) {
      this.logger.warn('Credenciais S3 ou Bucket Name não configurados nas variáveis de ambiente.');
      return;
    }

    this.bucketName = bucketName;
    this.s3Client = new S3Client({
      region,
      credentials: {
        accessKeyId,
        secretAccessKey,
      },
      ...(endpoint ? { endpoint, forcePathStyle: true } : {}),
    });
  }

  public getBucketName(): string {
    return this.bucketName;
  }

  public async uploadBuffer(buffer: Buffer, objectKey: string, contentType: string = 'application/octet-stream'): Promise<string | null> {
    if (!this.s3Client || !this.bucketName) {
      this.logger.error('S3Client não inicializado. Impossível realizar upload.');
      return null;
    }

    try {
      const cleanBucket = (this.bucketName || '').trim();
      const cleanKey = (objectKey || '').trim().replace(/^\/+/, '');
      const type = (contentType || 'application/octet-stream').trim();

      if (!cleanBucket || !cleanKey) {
        throw new Error('Bucket ou ObjectKey inválidos ou vazios.');
      }

      this.logger.log(`Enviando para S3 -> Bucket: "${cleanBucket}", Key: "${cleanKey}", ContentType: "${type}", Size: ${buffer.length} bytes`);

      await this.s3Client.send(
        new PutObjectCommand({
          Bucket: cleanBucket,
          Key: cleanKey,
          Body: buffer,
          ContentType: type,
        })
      );

      const region = process.env.AWS_REGION || 'us-east-1';
      const publicUrl = process.env.AWS_S3_PUBLIC_URL
        ? `${process.env.AWS_S3_PUBLIC_URL.trim()}/${cleanKey}`
        : `https://${cleanBucket}.s3.${region}.amazonaws.com/${cleanKey}`;

      this.logger.log(`Upload S3 bem-sucedido para object_key: ${cleanKey}`);
      return publicUrl;
    } catch (err: any) {
      this.logger.error(`Erro PUT no S3 (object_key: ${objectKey}): code=${err.name || err.Code}, message=${err.message}, requestId=${err.$metadata?.requestId}`, err.stack);
      throw err;
    }
  }

  public async uploadBase64(base64Data: string, folder: string, fileName: string): Promise<string | null> {
    if (!base64Data) return null;

    try {
      const rawB64 = base64Data.includes(',') ? base64Data.split(',')[1] : base64Data;
      const cleanBase64 = rawB64.replace(/[^A-Za-z0-9+/=]/g, '');
      const buffer = Buffer.from(cleanBase64, 'base64');

      if (buffer.length === 0) {
        this.logger.warn('Buffer gerado a partir do base64 está vazio.');
        return null;
      }

      const safeFolder = folder.replace(/[^a-zA-Z0-9_/]/g, '_');
      const safeName = fileName.replace(/[^a-zA-Z0-9._-]/g, '_');
      const objectKey = `${safeFolder}/${Date.now()}_${safeName}`;

      let contentType = 'application/octet-stream';
      if (base64Data.startsWith('data:image/png')) contentType = 'image/png';
      else if (base64Data.startsWith('data:image/webp')) contentType = 'image/webp';
      else if (base64Data.startsWith('data:application/pdf')) contentType = 'application/pdf';
      else if (base64Data.startsWith('data:image/')) contentType = 'image/jpeg';
      else if (safeName.endsWith('.png')) contentType = 'image/png';
      else if (safeName.endsWith('.pdf')) contentType = 'application/pdf';
      else if (safeName.endsWith('.jpg') || safeName.endsWith('.jpeg')) contentType = 'image/jpeg';

      return await this.uploadBuffer(buffer, objectKey, contentType);
    } catch (err: any) {
      this.logger.error(`Erro ao processar base64 para upload no S3: ${err.message}`);
      return null;
    }
  }

  public async deleteObject(objectKey: string): Promise<boolean> {
    if (!this.s3Client || !this.bucketName || !objectKey) return false;

    try {
      await this.s3Client.send(
        new DeleteObjectCommand({
          Bucket: this.bucketName.trim(),
          Key: objectKey.trim().replace(/^\/+/, ''),
        })
      );
      this.logger.log(`Objeto deletado do S3: ${objectKey}`);
      return true;
    } catch (err: any) {
      this.logger.error(`Erro ao deletar objeto do S3 (${objectKey}): code=${err.name || err.Code}, message=${err.message}`);
      return false;
    }
  }
}
