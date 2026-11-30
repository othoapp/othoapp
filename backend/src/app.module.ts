import { Module } from '@nestjs/common';
import { AppController } from './app.controller';
import { AppService } from './app.service';
import { ChatModule } from './chat/chat.module';
import { DatabaseModule } from './database/database.module';
import { AuthModule } from './auth/auth.module';
import { SupabaseModule } from './supabase/supabase.module';
import { LibraryModule } from './library/library.module';

@Module({
  imports: [DatabaseModule, SupabaseModule, AuthModule, ChatModule, LibraryModule],
  controllers: [AppController],
  providers: [AppService],
})
export class AppModule {}
