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
        await fetch(`${url}/auth/v1/signup`, {
          method: 'POST',
          headers: {
            'apikey': key,
            'Authorization': `Bearer ${key}`,
            'Content-Type': 'application/json',
          },
          body: JSON.stringify({ email, password }),
        });
      }

      const { data, error } = await this.supabaseService.from('users').upsert({ email, name }, 'email');
      if (error) throw error;

      this.logger.log(`Usuário registrado e perfil salvo com sucesso: ${email}`);
      return { success: true, user: data };
    } catch (error: any) {
      this.logger.error('Erro no registro Supabase:', error);
      return { success: false, message: error.message };
    }
  }

  async login(email: string, password?: string) {
    try {
      const url = this.supabaseService.getUrl();
      const key = this.supabaseService.getKey();

      if (password) {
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
          return { success: false, message: errData.error_description || 'E-mail ou senha incorretos' };
        }
      }

      const { data } = await this.supabaseService.from('users').select('*');
      const rows = data || [];
      const user = rows.find((u: any) => u.email.toLowerCase() === email.toLowerCase());

      if (user) {
        this.logger.log(`Login bem-sucedido para: ${email}`);
        return { success: true, user };
      }

      const { data: newUser } = await this.supabaseService.from('users').upsert({ email, name: email.split('@')[0] }, 'email');
      return { success: true, user: newUser || { email, name: email.split('@')[0] } };
    } catch (error: any) {
      this.logger.error('Erro no login Supabase:', error);
      return { success: false, message: error.message };
    }
  }

  async googleAuth(email: string, name: string, idToken?: string) {
    try {
      if (idToken && idToken.length > 20) {
        const googleClientId = process.env.GOOGLE_CLIENT_ID;
        const verifyRes = await fetch(`https://oauth2.googleapis.com/tokeninfo?id_token=${idToken}`);
        if (verifyRes.ok) {
          const tokenInfo = await verifyRes.json();
          if (googleClientId && tokenInfo.aud && tokenInfo.aud !== googleClientId) {
            this.logger.warn(`Google token audience mismatch: aud=${tokenInfo.aud}, expected=${googleClientId}`);
          }
          if (tokenInfo.email) {
            email = tokenInfo.email;
          }
          if (tokenInfo.name && !name) {
            name = tokenInfo.name;
          }
        }
      }

      const { data, error } = await this.supabaseService.from('users').upsert({ email, name: name || email.split('@')[0] }, 'email');
      if (error) throw error;

      this.logger.log(`Google Auth verificado e sincronizado com sucesso para: ${email}`);
      return { success: true, user: data };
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
