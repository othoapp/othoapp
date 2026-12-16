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

      // Executar migrações automáticas e seguras das tabelas do Otho
      await client.query(`
        CREATE TABLE IF NOT EXISTS library_files (
          id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
          user_id VARCHAR(255) NOT NULL,
          folder_id VARCHAR(255),
          file_name VARCHAR(255) NOT NULL,
          file_type VARCHAR(100) NOT NULL,
          file_size BIGINT DEFAULT 0,
          file_url TEXT NOT NULL,
          object_key TEXT NOT NULL,
          badge_text VARCHAR(100),
          created_at TIMESTAMP WITH TIME ZONE DEFAULT NOW()
        );
      `);
      await client.query(`
        CREATE TABLE IF NOT EXISTS user_subscriptions (
          id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
          user_email VARCHAR(255) NOT NULL UNIQUE,
          plan_name VARCHAR(100) NOT NULL DEFAULT 'Otho Essencial',
          status VARCHAR(50) NOT NULL DEFAULT 'active',
          monthly_price NUMERIC(10, 2) NOT NULL DEFAULT 49.90,
          periodicity VARCHAR(50) NOT NULL DEFAULT 'Mensal',
          next_billing_date TIMESTAMP WITH TIME ZONE DEFAULT (NOW() + INTERVAL '1 month'),
          usage_percentage INT DEFAULT 0,
          cancellation_date TIMESTAMP WITH TIME ZONE,
          created_at TIMESTAMP WITH TIME ZONE DEFAULT NOW(),
          updated_at TIMESTAMP WITH TIME ZONE DEFAULT NOW()
        );
      `);
      await client.query(`
        CREATE TABLE IF NOT EXISTS users (
          id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
          email VARCHAR(255) UNIQUE NOT NULL,
          name VARCHAR(255) NOT NULL,
          avatar_url TEXT,
          birth_date VARCHAR(50),
          created_at TIMESTAMP WITH TIME ZONE DEFAULT NOW(),
          updated_at TIMESTAMP WITH TIME ZONE DEFAULT NOW()
        );
      `);
      await client.query(`ALTER TABLE users ADD COLUMN IF NOT EXISTS birth_date VARCHAR(50);`);
      await client.query(`ALTER TABLE users ADD COLUMN IF NOT EXISTS avatar_url TEXT;`);
      await client.query(`ALTER TABLE users ADD COLUMN IF NOT EXISTS providers TEXT[] DEFAULT ARRAY['email'];`);
      await client.query(`ALTER TABLE library_files ADD COLUMN IF NOT EXISTS file_url TEXT;`);
      await client.query(`ALTER TABLE library_files ADD COLUMN IF NOT EXISTS object_key TEXT;`);
      await client.query(`ALTER TABLE library_files ADD COLUMN IF NOT EXISTS folder_id VARCHAR(255);`);
      await client.query(`ALTER TABLE library_files ADD COLUMN IF NOT EXISTS badge_text VARCHAR(100);`);
      await client.query(`ALTER TABLE library_files ADD COLUMN IF NOT EXISTS file_size BIGINT DEFAULT 0;`);
      await client.query(`ALTER TABLE library_files ADD COLUMN IF NOT EXISTS file_type VARCHAR(100);`);
      await client.query(`ALTER TABLE library_files ADD COLUMN IF NOT EXISTS file_name VARCHAR(255);`);
      await client.query(`ALTER TABLE chat_messages ADD COLUMN IF NOT EXISTS image_url TEXT;`);
      this.logger.log('Migrações de banco de dados executadas com sucesso.');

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
