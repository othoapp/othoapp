import { Injectable, Logger } from '@nestjs/common';
import { SupabaseService } from '../supabase/supabase.service';

@Injectable()
export class AuthService {
  private readonly logger = new Logger(AuthService.name);

  constructor(private readonly supabaseService: SupabaseService) {}

  async register(email: string, name: string, passwordHash?: string) {
    try {
      const { data, error } = await this.supabaseService.from('users').upsert({ email, name }, 'email');
      if (error) throw error;
      this.logger.log(`Usuário registrado/atualizado no Supabase: ${email}`);
      return { success: true, user: data };
    } catch (error: any) {
      this.logger.error('Erro no registro Supabase:', error);
      return { success: false, message: error.message };
    }
  }

  async login(email: string) {
    try {
      const supabaseUrl = process.env.SUPABASE_URL || 'https://apevvfyjnkqyhaxhajun.supabase.co';
      const supabaseKey = process.env.SUPABASE_KEY || process.env.SUPABASE_ANON_KEY || 'sb_publishable_GQXO_AmimwOvDoriJ07JBA__KeJT9vq';

      const res = await fetch(`${supabaseUrl}/rest/v1/users?email=eq.${encodeURIComponent(email)}&select=*`, {
        headers: {
          'apikey': supabaseKey,
          'Authorization': `Bearer ${supabaseKey}`,
        },
      });
      const rows = await res.json();
      if (Array.isArray(rows) && rows.length > 0) {
        this.logger.log(`Login bem-sucedido no Supabase para: ${email}`);
        return { success: true, user: rows[0] };
      }
      return { success: false, message: 'Usuário não encontrado' };
    } catch (error: any) {
      this.logger.error('Erro no login Supabase:', error);
      return { success: false, message: error.message };
    }
  }
}
