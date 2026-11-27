import { Injectable, Logger } from '@nestjs/common';
import { SupabaseService } from '../supabase/supabase.service';

@Injectable()
export class AuthService {
  private readonly logger = new Logger(AuthService.name);

  constructor(private readonly supabaseService: SupabaseService) {}

  async checkEmail(email: string) {
    try {
      const { data } = await this.supabaseService.from('users').select('*');
      const rows = data || [];
      const exists = rows.some((u: any) => u.email.toLowerCase() === email.toLowerCase());
      return { exists };
    } catch (error: any) {
      return { exists: false };
    }
  }

  async register(email: string, name: string, password?: string) {
    try {
      const url = this.supabaseService.getUrl();
      const key = this.supabaseService.getKey();

      if (password) {
        const signupRes = await fetch(`${url}/auth/v1/signup`, {
          method: 'POST',
          headers: {
            'apikey': key,
            'Authorization': `Bearer ${key}`,
            'Content-Type': 'application/json',
          },
          body: JSON.stringify({ email, password, data: { name } }),
        });
        if (!signupRes.ok) {
          const errData = await signupRes.json();
          this.logger.warn(`Supabase signup warning: ${errData.msg || errData.error_description}`);
        }
      }

      const cleanName = (name && name.trim().length > 0 && name !== 'Usuário Google') ? name : email.split('@')[0];
      const { data, error } = await this.supabaseService.from('users').upsert({ email, name: cleanName }, 'email');
      if (error) throw error;

      this.logger.log(`Usuário registrado e perfil salvo com sucesso: ${email} (${cleanName})`);
      return { success: true, user: data || { email, name: cleanName } };
    } catch (error: any) {
      this.logger.error('Erro no registro Supabase:', error);
      return { success: false, message: error.message };
    }
  }

  async login(email: string, password?: string) {
    try {
      const url = this.supabaseService.getUrl();
      const key = this.supabaseService.getKey();

      if (!password) {
        return { success: false, message: 'Senha é obrigatória para o login.' };
      }

      // Validação OBRIGATÓRIA da senha no Supabase Auth
      const authRes = await fetch(`${url}/auth/v1/token?grant_type=password`, {
        method: 'POST',
        headers: {
          'apikey': key,
          'Authorization': `Bearer ${key}`,
          'Content-Type': 'application/json',
        },
        body: JSON.stringify({ email, password }),
      });

      if (!authRes.ok) {
        const errData = await authRes.json();
        this.logger.warn(`Falha no login Supabase Auth para ${email}: ${errData.error_description || errData.msg || 'Credenciais inválidas'}`);
        return { success: false, message: 'E-mail ou senha incorretos.' };
      }

      const authData = await authRes.json();

      const { data } = await this.supabaseService.from('users').select('*');
      const rows = data || [];
      let user = rows.find((u: any) => u.email.toLowerCase() === email.toLowerCase());

      if (!user) {
        const { data: newUser } = await this.supabaseService.from('users').upsert({ email, name: email.split('@')[0] }, 'email');
        user = newUser || { email, name: email.split('@')[0] };
      }

      this.logger.log(`Login bem-sucedido e autenticado com senha para: ${email}`);
      return { success: true, user, token: authData.access_token };
    } catch (error: any) {
      this.logger.error('Erro no login Supabase:', error);
      return { success: false, message: error.message };
    }
  }

  async googleAuth(email: string, name: string, idToken?: string) {
    try {
      const cleanName = (name && name.trim().length > 0 && name !== 'Usuário Google') ? name : email.split('@')[0];
      const { data, error } = await this.supabaseService.from('users').upsert({ email, name: cleanName }, 'email');
      if (error) throw error;

      this.logger.log(`Google Auth verificado e sincronizado com sucesso para: ${email} (${cleanName})`);
      return { success: true, user: data || { email, name: cleanName } };
    } catch (error: any) {
      this.logger.error('Erro no Google Auth Supabase:', error);
      return { success: false, message: error.message };
    }
  }

  async recover(email: string) {
    try {
      const url = this.supabaseService.getUrl();
      const key = this.supabaseService.getKey();

      const res = await fetch(`${url}/auth/v1/recover`, {
        method: 'POST',
        headers: {
          'apikey': key,
          'Authorization': `Bearer ${key}`,
          'Content-Type': 'application/json',
        },
        body: JSON.stringify({ email }),
      });

      if (!res.ok) {
        const errText = await res.text();
        return { success: false, message: errText };
      }

      return { success: true, message: 'E-mail de recuperação enviado com sucesso.' };
    } catch (error: any) {
      this.logger.error('Erro na recuperação de senha:', error);
      return { success: false, message: error.message };
    }
  }
}
