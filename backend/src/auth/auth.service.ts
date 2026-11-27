import { Injectable, Logger } from '@nestjs/common';
import { SupabaseService } from '../supabase/supabase.service';

@Injectable()
export class AuthService {
  private readonly logger = new Logger(AuthService.name);

  constructor(private readonly supabaseService: SupabaseService) {}

  async checkEmail(email: string) {
    try {
      const url = this.supabaseService.getUrl();
      const key = this.supabaseService.getKey();
      const res = await fetch(`${url}/rest/v1/users?email=eq.${encodeURIComponent(email)}&select=email`, {
        headers: {
          'apikey': key,
          'Authorization': `Bearer ${key}`,
        },
      });
      const rows = await res.json();
      return { exists: Array.isArray(rows) && rows.length > 0 };
    } catch (error: any) {
      return { exists: false };
    }
  }

  async register(email: string, name: string, password?: string, birthDate?: string) {
    try {
      const url = this.supabaseService.getUrl();
      const key = this.supabaseService.getKey();

      let supabaseUid: string | null = null;

      if (password) {
        // 1. Criar e auto-confirmar e-mail no Supabase Auth usando a Admin API (Service Role Key)
        const adminRes = await fetch(`${url}/auth/v1/admin/users`, {
          method: 'POST',
          headers: {
            'apikey': key,
            'Authorization': `Bearer ${key}`,
            'Content-Type': 'application/json',
          },
          body: JSON.stringify({
            email,
            password,
            email_confirm: true,
            user_metadata: { name },
          }),
        });

        if (adminRes.ok) {
          const adminData = await adminRes.json();
          supabaseUid = adminData.id || adminData.user?.id || null;
        } else {
          // Se usuario ja existia ou admin API falhou, tenta signup tradicional
          const signupRes = await fetch(`${url}/auth/v1/signup`, {
            method: 'POST',
            headers: {
              'apikey': key,
              'Authorization': `Bearer ${key}`,
              'Content-Type': 'application/json',
            },
            body: JSON.stringify({ email, password, data: { name } }),
          });
          if (signupRes.ok) {
            const signupData = await signupRes.json();
            supabaseUid = signupData.user?.id || signupData.id || null;
          }
        }
      }

      const cleanName = (name && name.trim().length > 0 && name !== 'Usuário Google') ? name : email.split('@')[0];

      const payload: any = {
        email,
        name: cleanName,
      };
      if (supabaseUid) {
        payload.id = supabaseUid;
        payload.auth_user_id = supabaseUid;
      }
      if (birthDate) {
        payload.birth_date = birthDate;
      }

      const { data, error } = await this.supabaseService.from('users').upsert(payload, 'email');
      if (error) throw error;

      this.logger.log(`Usuário registrado e confirmado com sucesso no Supabase Auth: ${email}`);
      return { success: true, user: data || payload };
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

      // Validação da senha no Supabase Auth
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
        const errDesc = errData.error_description || errData.msg || errData.message || '';
        this.logger.warn(`Falha no login Supabase Auth para ${email}: ${errDesc}`);

        if (errDesc.toLowerCase().includes('email not confirmed')) {
          return { success: false, message: 'Seu e-mail ainda não foi confirmado no Supabase.' };
        }
        return { success: false, message: 'E-mail ou senha incorretos.' };
      }

      const authData = await authRes.json();
      const authUser = authData.user;

      // Buscar perfil na tabela public.users
      const userRes = await fetch(`${url}/rest/v1/users?email=eq.${encodeURIComponent(email)}&select=*`, {
        headers: {
          'apikey': key,
          'Authorization': `Bearer ${key}`,
        },
      });
      const userRows = await userRes.json();
      let user = Array.isArray(userRows) && userRows.length > 0 ? userRows[0] : null;

      const fallbackName = authUser?.user_metadata?.full_name || email.split('@')[0];
      if (!user || !user.name) {
        const newPayload: any = {
          email,
          name: user?.name || fallbackName,
          birth_date: user?.birth_date || null,
          avatar_url: user?.avatar_url || null,
        };
        if (authUser?.id) {
          newPayload.id = authUser.id;
          newPayload.auth_user_id = authUser.id;
        }

        const { data: newUser } = await this.supabaseService.from('users').upsert(newPayload, 'email');
        user = newUser || newPayload;
      }

      this.logger.log(`Login bem-sucedido e autenticado com senha para: ${email}`);
      return { success: true, user, token: authData.access_token };
    } catch (error: any) {
      this.logger.error('Erro no login Supabase:', error);
      return { success: false, message: error.message };
    }
  }

  async googleAuth(idToken: string, birthDate?: string) {
    try {
      const url = this.supabaseService.getUrl();
      const key = this.supabaseService.getKey();

      const authRes = await fetch(`${url}/auth/v1/token?grant_type=id_token`, {
        method: 'POST',
        headers: {
          'apikey': key,
          'Authorization': `Bearer ${key}`,
          'Content-Type': 'application/json',
        },
        body: JSON.stringify({
          provider: 'google',
          id_token: idToken,
        }),
      });

      if (!authRes.ok) {
        const errText = await authRes.text();
        this.logger.error(`Erro ao autenticar Google ID Token no Supabase Auth: ${errText}`);
        return { success: false, message: `Falha na autenticação Google: ${errText}` };
      }

      const authData = await authRes.json();
      const supabaseUser = authData.user;
      if (!supabaseUser || !supabaseUser.id || !supabaseUser.email) {
        return { success: false, message: 'Dados de usuário inválidos retornados pelo Supabase Auth.' };
      }

      const uid = supabaseUser.id;
      const email = supabaseUser.email;
      const metadata = supabaseUser.user_metadata || {};
      const name = metadata.full_name || metadata.name || email.split('@')[0];
      const avatarUrl = metadata.avatar_url || metadata.picture || null;

      const userRes = await fetch(`${url}/rest/v1/users?email=eq.${encodeURIComponent(email)}&select=*`, {
        headers: {
          'apikey': key,
          'Authorization': `Bearer ${key}`,
        },
      });
      const userRows = await userRes.json();
      const existingUser = Array.isArray(userRows) && userRows.length > 0 ? userRows[0] : null;

      const userPayload: any = {
        id: uid,
        auth_user_id: uid,
        email: email,
        name: (existingUser?.name && existingUser.name !== 'Usuário Google') ? existingUser.name : name,
        avatar_url: avatarUrl || existingUser?.avatar_url || null,
        birth_date: birthDate || existingUser?.birth_date || null,
      };

      const { data, error } = await this.supabaseService.from('users').upsert(userPayload, 'email');
      if (error) throw error;

      this.logger.log(`Google Auth concluído com sucesso para UID ${uid} (${email})`);
      return {
        success: true,
        user: data || userPayload,
        access_token: authData.access_token,
        refresh_token: authData.refresh_token,
      };
    } catch (error: any) {
      this.logger.error('Erro geral no googleAuth:', error);
      return { success: false, message: error.message };
    }
  }

  async updateProfile(email: string, name?: string, birthDate?: string, avatarUrl?: string) {
    try {
      const url = this.supabaseService.getUrl();
      const key = this.supabaseService.getKey();

      const userRes = await fetch(`${url}/rest/v1/users?email=eq.${encodeURIComponent(email)}&select=*`, {
        headers: {
          'apikey': key,
          'Authorization': `Bearer ${key}`,
        },
      });
      const userRows = await userRes.json();
      const existingUser = Array.isArray(userRows) && userRows.length > 0 ? userRows[0] : null;

      const payload: any = { email };
      if (existingUser?.id) {
        payload.id = existingUser.id;
        payload.auth_user_id = existingUser.id;
      }
      payload.name = name !== undefined ? name : (existingUser?.name || email.split('@')[0]);
      payload.birth_date = birthDate !== undefined ? birthDate : (existingUser?.birth_date || null);
      payload.avatar_url = avatarUrl !== undefined ? avatarUrl : (existingUser?.avatar_url || null);

      const { data, error } = await this.supabaseService.from('users').upsert(payload, 'email');
      if (error) throw error;

      this.logger.log(`Perfil atualizado com sucesso no Supabase para: ${email}`);
      return { success: true, user: data || payload };
    } catch (error: any) {
      this.logger.error('Erro ao atualizar perfil no Supabase:', error);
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
