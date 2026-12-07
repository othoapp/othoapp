import { Controller, Post, Get, Delete, Body, Param, Query, HttpException, HttpStatus, Logger } from '@nestjs/common';
import { S3StorageService } from './s3.service';

@Controller('api/storage')
export class StorageController {
  private readonly logger = new Logger(StorageController.name);

  constructor(private readonly s3StorageService: S3StorageService) {}

  @Get('health')
  async healthCheck() {
    const bucket = this.s3StorageService.getBucketName();
    return {
      status: 'ok',
      bucket: bucket,
      message: 'Cloudflare R2 storage service is operational',
    };
  }

  @Post('upload')
  async uploadFile(@Body() body: { userEmail?: string; name?: string; fileType?: string; fileSize?: string; fileBase64?: string; folder?: string }) {
    const { userEmail, name, fileType, fileBase64, folder } = body;

    if (!fileBase64) {
      throw new HttpException('fileBase64 is required', HttpStatus.BAD_REQUEST);
    }

    const safeFolder = (folder || `user/${userEmail || 'general'}`).replace(/[^a-zA-Z0-9_/]/g, '_');
    const safeName = (name || `file_${Date.now()}.bin`).replace(/[^a-zA-Z0-9._-]/g, '_');

    try {
      const fileUrl = await this.s3StorageService.uploadBase64(fileBase64, safeFolder, safeName);
      if (!fileUrl) {
        throw new HttpException('Failed to upload file to Cloudflare R2', HttpStatus.INTERNAL_SERVER_ERROR);
      }

      return {
        success: true,
        fileUrl,
        name: safeName,
        message: 'File successfully uploaded to Cloudflare R2',
      };
    } catch (err: any) {
      this.logger.error(`Error in upload endpoint: ${err.message}`);
      throw new HttpException(err.message || 'Upload error', HttpStatus.INTERNAL_SERVER_ERROR);
    }
  }

  @Get('signed-url')
  async getSignedUrlByQuery(@Query('key') key: string, @Query('expires') expires?: string) {
    if (!key) {
      throw new HttpException('Object key query parameter is required', HttpStatus.BAD_REQUEST);
    }
    const expiresIn = expires ? parseInt(expires, 10) : 3600;
    const url = await this.s3StorageService.getSignedUrlForObject(key, expiresIn);
    if (!url) {
      throw new HttpException('Could not generate signed URL', HttpStatus.NOT_FOUND);
    }
    return { success: true, signedUrl: url, expiresIn };
  }

  @Get('signed-url/:key')
  async getSignedUrl(@Param('key') key: string, @Query('expires') expires?: string) {
    const decodedKey = decodeURIComponent(key);
    const expiresIn = expires ? parseInt(expires, 10) : 3600;
    const url = await this.s3StorageService.getSignedUrlForObject(decodedKey, expiresIn);
    if (!url) {
      throw new HttpException('Could not generate signed URL', HttpStatus.NOT_FOUND);
    }
    return { success: true, signedUrl: url, expiresIn };
  }

  @Delete(':key')
  async deleteFile(@Param('key') key: string) {
    const decodedKey = decodeURIComponent(key);
    const success = await this.s3StorageService.deleteObject(decodedKey);
    if (!success) {
      throw new HttpException('Failed to delete file from storage', HttpStatus.INTERNAL_SERVER_ERROR);
    }
    return { success: true, message: 'File deleted successfully from Cloudflare R2' };
  }
}
