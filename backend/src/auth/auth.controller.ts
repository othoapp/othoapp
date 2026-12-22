import { Controller, Post, Get, Body, Param, HttpCode, HttpStatus, Logger } from '@nestjs/common';
import { AuthService } from './auth.service';

@Controller('auth')
export class AuthController {
  private readonly logger = new Logger(AuthController.name);
  constructor(private readonly authService: AuthService) {}

  @Get('audit-duplicates')
  async auditDuplicates() {
    return await this.authService.auditDuplicates();
  }

  @Post('check-email')
  @HttpCode(HttpStatus.OK)
  async checkEmail(@Body('email') email: string) {
    return await this.authService.checkEmail(email);
  }

  @Post('send-otp')
  @HttpCode(HttpStatus.OK)
  async sendOtp(@Body('email') email: string) {
    return await this.authService.sendOtp(email);
  }

  @Post('verify-otp')
  @HttpCode(HttpStatus.OK)
  async verifyOtp(@Body('email') email: string, @Body('token') token: string) {
    return await this.authService.verifyOtp(email, token);
  }

  @Post('register')
  @HttpCode(HttpStatus.OK)
  async register(@Body() body: any) {
    const email = body?.email || '';
    const name = body?.name || '';
    const password = body?.password;
    const birthDate = body?.birthDate || body?.birth_date;
    return await this.authService.register(email, name, password, birthDate);
  }

  @Post('login')
  @HttpCode(HttpStatus.OK)
  async login(@Body('email') email: string, @Body('password') password?: string) {
    return await this.authService.login(email, password);
  }

  @Post('google')
  @HttpCode(HttpStatus.OK)
  async google(@Body() body: any) {
    this.logger.log(`GOOGLE ENDPOINT BODY: ${JSON.stringify(body)}`);
    const email = body?.email || body?.emailAddress || '';
    const name = body?.name || body?.displayName || '';
    const idToken = body?.idToken || body?.id_token || '';
    const birthDate = body?.birthDate || body?.birth_date || '';
    return await this.authService.googleAuth(email, name, idToken, birthDate);
  }

  @Post('update-profile')
  @HttpCode(HttpStatus.OK)
  async updateProfile(@Body() body: any) {
    this.logger.log(`POST /auth/update-profile chamado com body: ${JSON.stringify(body)}`);
    const email = body?.email || '';
    const name = body?.name;
    const birthDate = body?.birthDate || body?.birth_date;
    const avatarUrl = body?.avatarUrl || body?.avatar_url;
    const userId = body?.userId || body?.user_id || body?.id;
    return await this.authService.updateProfile(email, name, birthDate, avatarUrl, userId);
  }

  @Get('profile/:email')
  @HttpCode(HttpStatus.OK)
  async getProfile(@Param('email') email: string) {
    return await this.authService.getProfile(email);
  }

  @Get('sync-users')
  @HttpCode(HttpStatus.OK)
  async syncUsers() {
    return await this.authService.syncAllAuthUsersToPublicTable();
  }

  @Post('recover')
  @HttpCode(HttpStatus.OK)
  async recover(@Body('email') email: string) {
    return await this.authService.recover(email);
  }
}
