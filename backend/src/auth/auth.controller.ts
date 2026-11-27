import { Controller, Post, Body, HttpCode, HttpStatus } from '@nestjs/common';
import { AuthService } from './auth.service';

@Controller('auth')
export class AuthController {
  constructor(private readonly authService: AuthService) {}

  @Post('check-email')
  @HttpCode(HttpStatus.OK)
  async checkEmail(@Body('email') email: string) {
    return await this.authService.checkEmail(email);
  }

  @Post('register')
  @HttpCode(HttpStatus.OK)
  async register(@Body('email') email: string, @Body('name') name: string, @Body('password') password?: string) {
    return await this.authService.register(email, name, password);
  }

  @Post('login')
  @HttpCode(HttpStatus.OK)
  async login(@Body('email') email: string, @Body('password') password?: string) {
    return await this.authService.login(email, password);
  }

  @Post('google')
  @HttpCode(HttpStatus.OK)
  async google(@Body('email') email: string, @Body('name') name: string, @Body('idToken') idToken?: string) {
    return await this.authService.googleAuth(email, name, idToken);
  }

  @Post('recover')
  @HttpCode(HttpStatus.OK)
  async recover(@Body('email') email: string) {
    return await this.authService.recover(email);
  }
}
