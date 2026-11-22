import { Injectable, Logger } from '@nestjs/common';
import { DatabaseService } from '../database/database.service';

@Injectable()
export class AuthService {
  private readonly logger = new Logger(AuthService.name);

  constructor(private readonly databaseService: DatabaseService) {}

  async register(email: string, name: string, passwordHash?: string) {
    try {
      const result = await this.databaseService.query(
        `INSERT INTO users (email, name) VALUES ($1, $2) ON CONFLICT (email) DO UPDATE SET name = EXCLUDED.name RETURNING *`,
        [email, name]
      );
      this.logger.log(`Usuário registrado/atualizado com sucesso: ${email}`);
      return { success: true, user: result.rows[0] };
    } catch (error: any) {
      this.logger.error('Erro no registro:', error);
      return { success: false, message: error.message };
    }
  }

  async login(email: string) {
    try {
      const result = await this.databaseService.query(
        `SELECT * FROM users WHERE email = $1`,
        [email]
      );
      if (result.rows.length > 0) {
        this.logger.log(`Login bem-sucedido para: ${email}`);
        return { success: true, user: result.rows[0] };
      }
      return { success: false, message: 'Usuário não encontrado' };
    } catch (error: any) {
      this.logger.error('Erro no login:', error);
      return { success: false, message: error.message };
    }
  }
}
