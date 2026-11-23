import { Injectable, Logger } from '@nestjs/common';
import { SupabaseService } from '../supabase/supabase.service';

@Injectable()
export class AuthService {
  private readonly logger = new Logger(AuthService.name);

  constructor(private readonly supabaseService: SupabaseService) {}

  async register(email: string, name: string, passwordHash?: string) {
    try {
      const supabase = this.supabaseService.getClient();
      const { data, error } = await supabase
        .from('users')
        .upsert({ email, name }, { onConflict: 'email' })
        .select()
        .single();

      if (error) {
        // Fallback para inserção simples se upsert falhar por conflito de chave
        const { data: insertData, error: insertError } = await supabase
          .from('users')
          .insert({ email, name })
          .select()
          .single();
        if (insertError) throw insertError;
        this.logger.log(`Usuário cadastrado no Supabase: ${email}`);
        return { success: true, user: insertData };
      }

      this.logger.log(`Usuário registrado/atualizado no Supabase: ${email}`);
      return { success: true, user: data };
    } catch (error: any) {
      this.logger.error('Erro no registro Supabase:', error);
      return { success: false, message: error.message };
    }
  }

  async login(email: string) {
    try {
      const supabase = this.supabaseService.getClient();
      const { data, error } = await supabase
        .from('users')
        .select()
        .eq('email', email)
        .maybeSingle();

      if (error || !data) {
        return { success: false, message: 'Usuário não encontrado' };
      }

      this.logger.log(`Login bem-sucedido no Supabase para: ${email}`);
      return { success: true, user: data };
    } catch (error: any) {
      this.logger.error('Erro no login Supabase:', error);
      return { success: false, message: error.message };
    }
  }
}
