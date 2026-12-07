import { Module } from '@nestjs/common';
import { S3StorageService } from './s3.service';
import { StorageController } from './storage.controller';

@Module({
  controllers: [StorageController],
  providers: [S3StorageService],
  exports: [S3StorageService],
})
export class S3Module {}
