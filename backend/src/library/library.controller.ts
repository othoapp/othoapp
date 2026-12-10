import { Controller, Get, Post, Delete, Body, Param, Query } from '@nestjs/common';
import { LibraryService } from './library.service';

@Controller('library')
export class LibraryController {
  constructor(private readonly libraryService: LibraryService) {}

  @Get('files')
  async getFiles(@Query('userEmail') userEmail: string) {
    return await this.libraryService.getFiles(userEmail);
  }

  @Post('upload')
  async uploadFile(
    @Body('userEmail') userEmail: string,
    @Body('name') name: string,
    @Body('fileType') fileType: string,
    @Body('fileSize') fileSize: string,
    @Body('fileBase64') fileBase64: string,
    @Body('folderId') folderId?: string,
    @Body('badgeText') badgeText?: string,
  ) {
    return await this.libraryService.uploadFile(userEmail, name, fileType, fileSize, fileBase64, folderId, badgeText);
  }

  @Delete('files/:id(*)')
  async deleteFile(
    @Param('id') id: string,
    @Query('userEmail') userEmail?: string,
    @Query('fileUrl') fileUrl?: string,
    @Query('fileName') fileName?: string,
  ) {
    return await this.libraryService.deleteFileAdvanced(id, userEmail, fileUrl, fileName);
  }
}
