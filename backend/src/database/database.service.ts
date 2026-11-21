import { Injectable, Logger, OnModuleDestroy, OnModuleInit } from '@nestjs/common';
import { Pool } from 'pg';

@Injectable()
export class DatabaseService implements OnModuleInit, OnModuleDestroy {
  private readonly logger = new Logger(DatabaseService.name);
  private pool: Pool;

  async onModuleInit() {
    const connectionString = process.env.DATABASE_URL;
    if (!connectionString) {
      this.logger.warn('DATABASE_URL não está configurada. O banco de dados PostgreSQL não será conectado.');
      return;
    }

    try {
      this.pool = new Pool({
        connectionString,
        ssl: {
          rejectUnauthorized: false, // Necessário para PostgreSQL no Render
        },
      });

      const client = await this.pool.connect();
      this.logger.log('Conexão bem-sucedida com o PostgreSQL no Render!');
      client.release();
    } catch (error) {
      this.logger.error('Erro ao conectar ao PostgreSQL:', error);
    }
  }

  async onModuleDestroy() {
    if (this.pool) {
      await this.pool.end();
      this.logger.log('Pool de conexões do PostgreSQL encerrado.');
    }
  }

  async query(text: string, params?: any[]) {
    if (!this.pool) {
      throw new Error('Database pool não está inicializado.');
    }
    return this.pool.query(text, params);
  }
}
