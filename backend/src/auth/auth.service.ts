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
      const serviceKey = process.env.SUPABASE_SERVICE_ROLE_KEY || key;
      const headers: Record<string, string> = { 'apikey': key };
      if (serviceKey && serviceKey.split('.').length === 3) {
        headers['Authorization'] = `Bearer ${serviceKey}`;
      }

      const res = await fetch(`${url}/rest/v1/users?email=eq.${encodeURIComponent(email)}&select=email`, {
        headers: headers,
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
      let userToken: string | null = null;
      let authErrorMessage: string | null = null;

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
            userToken = signupData.access_token || null;
          } else {
            const signupErr = await signupRes.json();
            authErrorMessage = signupErr.msg || signupErr.error_description || signupErr.message || 'Falha ao criar usuário no Supabase Authentication.';
          }
        }
      }

      // REGRA DE OURO: SE NÃO FOI CRIADO NO SUPABASE AUTHENTICATION, INTERROMPE O CADASTRO!
      if (!supabaseUid) {
        this.logger.error(`Cadastro interrompido: Falha no Supabase Authentication para ${email}: ${authErrorMessage}`);
        if (authErrorMessage && authErrorMessage.toLowerCase().includes('rate limit')) {
          return {
            success: false,
            message: 'Limite de envio de e-mails do Supabase atingido. Cadastre a chave SUPABASE_SERVICE_ROLE_KEY nas Environment Variables do Render para cadastrar sem limites.',
          };
        }
        return {
          success: false,
          message: authErrorMessage || 'Não foi possível cadastrar a conta no Supabase Authentication.',
        };
      }

      const cleanName = (name && name.trim().length > 0 && name !== 'Usuário Google') ? name : email.split('@')[0];

      // 2. Gravar na tabela public.users
      const payload: any = {
        email,
        name: cleanName,
      };
      payload.id = supabaseUid;
      if (birthDate) {
        payload.birth_date = birthDate;
      }

      const { data, error } = await this.supabaseService.from('users', userToken || undefined).upsert(payload);
      if (error) {
        this.logger.error(`Erro ao gravar perfil public.users para ${email}: ${JSON.stringify(error)}`);
        throw error;
      }

      this.logger.log(`Usuário cadastrado com sucesso: ${email} (Nome: ${cleanName}, Nascimento: ${birthDate})`);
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

      // 1. Validação obrigatória da senha no Supabase Auth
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
      const userToken = authData.access_token;

      // 2. Buscar perfil existente na tabela public.users
      const { data: userRows } = await this.supabaseService.from('users', userToken).select('*');
      const rows = Array.isArray(userRows) ? userRows : [];
      let user = rows.find((u: any) => u.email && u.email.toLowerCase() === email.toLowerCase());

      const metadataName = authUser?.user_metadata?.name || authUser?.user_metadata?.full_name;
      const emailPrefix = email.split('@')[0];

      if (!user || !user.name || user.name === emailPrefix) {
        const cleanName = (metadataName && metadataName.trim().length > 0 && metadataName !== emailPrefix)
          ? metadataName
          : (user?.name && user.name !== emailPrefix ? user.name : emailPrefix);

        const newPayload: any = {
          email,
          name: cleanName,
          birth_date: user?.birth_date || null,
          avatar_url: user?.avatar_url || null,
        };
        if (authUser?.id) {
          newPayload.id = authUser.id;
        }

        const { data: newUser } = await this.supabaseService.from('users', userToken).upsert(newPayload);
        user = newUser || newPayload;
      }

      this.logger.log(`Login bem-sucedido para: ${email} (Nome: ${user.name}, Nascimento: ${user.birth_date})`);
      return { success: true, user, token: authData.access_token };
    } catch (error: any) {
      this.logger.error('Erro no login Supabase:', error);
      return { success: false, message: error.message };
    }
  }

  async googleAuth(email: string, name: string, idToken?: string, birthDate?: string) {
    try {
      const url = this.supabaseService.getUrl();
      const key = this.supabaseService.getKey();

      if (!email || !email.includes('@')) {
        return { success: false, message: 'E-mail do Google inválido ou não fornecido.' };
      }

      let supabaseUid: string | null = null;
      let realEmail = email;
      let realName = name;
      let realAvatarUrl: string | null = null;

      // 1. Tentar trocar o Google ID Token no Supabase Auth para obter o provedor 'google'
      if (idToken && idToken.length > 20) {
        const tokenRes = await fetch(`${url}/auth/v1/token?grant_type=id_token`, {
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

        if (tokenRes.ok) {
          const tokenData = await tokenRes.json();
          if (tokenData.user) {
            supabaseUid = tokenData.user.id;
            realEmail = tokenData.user.email || realEmail;
            const meta = tokenData.user.user_metadata || {};
            realName = meta.full_name || meta.name || realName;
            realAvatarUrl = meta.avatar_url || meta.picture || null;
          }
        }
      }

      // 2. Se o token exchange direto falhou, cria/busca via Admin API configurando app_metadata provider 'google'
      if (!supabaseUid && realEmail) {
        const adminRes = await fetch(`${url}/auth/v1/admin/users`, {
          method: 'POST',
          headers: {
            'apikey': key,
            'Authorization': `Bearer ${key}`,
            'Content-Type': 'application/json',
          },
          body: JSON.stringify({
            email: realEmail,
            email_confirm: true,
            app_metadata: { provider: 'google', providers: ['google'] },
            user_metadata: { name: realName, avatar_url: realAvatarUrl },
          }),
        });

        if (adminRes.ok) {
          const adminData = await adminRes.json();
          supabaseUid = adminData.id || adminData.user?.id || null;
        } else {
          const listRes = await fetch(`${url}/auth/v1/admin/users`, {
            headers: {
              'apikey': key,
              'Authorization': `Bearer ${key}`,
            },
          });
          if (listRes.ok) {
            const listData = await listRes.json();
            const found = listData.users?.find((u: any) => u.email.toLowerCase() === realEmail.toLowerCase());
            if (found) supabaseUid = found.id;
          }
        }
      }

      const cleanName = (realName && realName.trim().length > 0 && realName !== 'Usuário Google') ? realName : realEmail.split('@')[0];

      // 3. Persistir na tabela public.users
      const userPayload: any = {
        email: realEmail,
        name: cleanName,
        avatar_url: realAvatarUrl,
      };
      if (supabaseUid) {
        userPayload.id = supabaseUid;
      }
      if (birthDate) {
        userPayload.birth_date = birthDate;
      }

      const { data, error } = await this.supabaseService.from('users').upsert(userPayload);
      if (error) throw error;

      this.logger.log(`Google Auth concluído com sucesso com provedor 'google' para ${realEmail} (UID: ${supabaseUid})`);
      return {
        success: true,
        user: data || userPayload,
      };
    } catch (error: any) {
      this.logger.error('Erro geral no googleAuth:', error);
      return { success: false, message: error.message };
    }
  }

  async updateProfile(email: string, name?: string, birthDate?: string, avatarUrl?: string) {
    try {
      const { data: userRows } = await this.supabaseService.from('users').select('*');
      const rows = Array.isArray(userRows) ? userRows : [];
      const existingUser = rows.find((u: any) => u.email && u.email.toLowerCase() === email.toLowerCase());

      const payload: any = { email };
      if (existingUser?.id) {
        payload.id = existingUser.id;
      }
      payload.name = name !== undefined ? name : (existingUser?.name || email.split('@')[0]);
      payload.birth_date = birthDate !== undefined ? birthDate : (existingUser?.birth_date || null);
      payload.avatar_url = avatarUrl !== undefined ? avatarUrl : (existingUser?.avatar_url || null);

      const { data, error } = await this.supabaseService.from('users').upsert(payload);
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
