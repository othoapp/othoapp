import { Controller, Post, Body, Get, HttpCode, HttpStatus } from '@nestjs/common';
import { ChatService } from './chat.service';

@Controller('chat')
export class ChatController {
  constructor(private readonly chatService: ChatService) {}

  @Post('message')
  @HttpCode(HttpStatus.OK)
  async sendMessage(@Body('message') message: string) {
    return await this.chatService.handleMessage(message);
  }

  @Get('status')
  getStatus() {
    return { status: 'online', service: 'Otho Chat AI' };
  }
}
