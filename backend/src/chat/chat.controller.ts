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
    @Body('imageBase64List') imageBase64List?: string[],
    @Body('chatId') chatId?: string,
    @Body('userEmail') userEmail?: string,
    @Body('aiId') aiId?: string,
    @Body('userToken') userToken?: string,
  ) {
    return await this.chatService.handleMessage(message, imageBase64, chatId, userEmail, aiId, userToken, imageBase64List);
  }

  @Get('conversations')
  async getConversations(@Query('userEmail') userEmail: string, @Query('email') email?: string) {
    const targetEmail = userEmail || email || '';
    return await this.chatService.getUserConversations(targetEmail);
  }

  @Get(':id/messages')
  async getMessages(@Param('id') chatId: string) {
    return await this.chatService.getMessages(chatId);
  }

  @Get('history')
  async getHistory(@Query('email') email: string, @Query('userEmail') userEmail?: string) {
    const targetEmail = userEmail || email || '';
    return await this.chatService.getUserChatHistory(targetEmail);
  }

  @Get('debug-schema')
  async getDebugSchema() {
    return await this.chatService.getDebugSchema();
  }

  @Delete('all/history')
  @HttpCode(HttpStatus.OK)
  async clearAllChats(@Body('userEmail') userEmail?: string) {
    return await this.chatService.clearAllChats(userEmail);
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

  @Get('status')
  getStatus() {
    return { status: 'online', service: 'Otho Chat AI' };
  }
}
