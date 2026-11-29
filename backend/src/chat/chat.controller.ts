import { Controller, Post, Delete, Patch, Body, Param, Get, Query, HttpCode, HttpStatus } from '@nestjs/common';
import { ChatService } from './chat.service';

@Controller('chat')
export class ChatController {
  constructor(private readonly chatService: ChatService) {}

  @Post('message')
  @HttpCode(HttpStatus.OK)
  async sendMessage(
    @Body('message') message: string,
    @Body('imageBase64') imageBase64?: string,
    @Body('chatId') chatId?: string,
    @Body('userEmail') userEmail?: string,
    @Body('aiId') aiId?: string,
  ) {
    return await this.chatService.handleMessage(message, imageBase64, chatId, userEmail, aiId);
  }

  @Get('history')
  async getHistory(@Query('email') email: string) {
    return await this.chatService.getUserChatHistory(email);
  }

  @Delete(':id')
  @HttpCode(HttpStatus.OK)
  async deleteChat(@Param('id') chatId: string) {
    return await this.chatService.deleteChat(chatId);
  }

  @Patch(':id')
  @HttpCode(HttpStatus.OK)
  async updateChat(
    @Param('id') chatId: string,
    @Body('title') title?: string,
    @Body('isPinned') isPinned?: boolean,
    @Body('userEmail') userEmail?: string,
  ) {
    return await this.chatService.updateChat(chatId, title, isPinned, userEmail);
  }

  @Delete('all/history')
  @HttpCode(HttpStatus.OK)
  async clearAllChats(@Body('userEmail') userEmail?: string) {
    return await this.chatService.clearAllChats(userEmail);
  }

  @Get('status')
  getStatus() {
    return { status: 'online', service: 'Otho Chat AI' };
  }
}
