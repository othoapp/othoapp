import { Injectable, Logger, OnModuleInit } from '@nestjs/common';

@Injectable()
export class SupabaseService implements OnModuleInit {
  private readonly logger = new Logger(SupabaseService.name);
  private readonly url = process.env.SUPABASE_URL || 'https://apevvfyjnkqyhaxhajun.supabase.co';
  private readonly serviceRoleKey = process.env.SUPABASE_SERVICE_ROLE_KEY || '';
  private readonly key = process.env.SUPABASE_SERVICE_ROLE_KEY || process.env.SUPABASE_KEY || process.env.SUPABASE_ANON_KEY || 'sb_publishable_GQXO_AmimwOvDoriJ07JBA__KeJT9vq';

  onModuleInit() {
    if (!process.env.SUPABASE_SERVICE_ROLE_KEY) {
      this.logger.warn('[SUPABASE AVISO] SUPABASE_SERVICE_ROLE_KEY não está configurada no ambiente do Render. As operações administrativas na tabela public.users podem ser bloqueadas pelo RLS.');
    } else {
      this.logger.log('[SUPABASE OK] SUPABASE_SERVICE_ROLE_KEY configurada com privilégios administrativos no backend.');
    }
  }

  getUrl() {
    return this.url;
  }

  getKey() {
    return this.key;
  }

  getServiceRoleKey() {
    return this.serviceRoleKey || this.key;
  }

  from(table: string, userToken?: string) {
    const adminKey = this.getServiceRoleKey();
    const bearerToken = userToken || adminKey;
    const headers: Record<string, string> = {
      'apikey': adminKey,
      'Authorization': `Bearer ${bearerToken}`,
    };

    return {
      select: async (query = '*') => {
        try {
          const endpoint = `${this.url}/rest/v1/${table}?select=${encodeURIComponent(query)}`;
          const res = await fetch(endpoint, { headers });
          const status = res.status;
          const text = await res.text();
          this.logger.log(`Supabase REST SELECT [${table}] HTTP Status: ${status}`);
          if (!res.ok) {
            this.logger.error(`Supabase SELECT erro HTTP ${status}: ${text}`);
            throw new Error(`HTTP ${status}: ${text}`);
          }
          const json = text ? JSON.parse(text) : null;
          return { data: json, error: null };
        } catch (err: any) {
          this.logger.error(`Supabase select error em ${table}: ${err.message}`);
          return { data: null, error: err };
        }
      },
      insert: async (data: any) => {
        try {
          const endpoint = `${this.url}/rest/v1/${table}`;
          this.logger.log(`Supabase REST INSERT [${table}] Endpoint: ${endpoint}`);
          const res = await fetch(endpoint, {
            method: 'POST',
            headers: {
              ...headers,
              'Content-Type': 'application/json',
              'Prefer': 'return=representation',
            },
            body: JSON.stringify(data),
          });
          const status = res.status;
          const text = await res.text();
          this.logger.log(`Supabase REST INSERT [${table}] HTTP Status: ${status}, Response: ${text.substring(0, 300)}`);
          if (!res.ok) {
            throw new Error(`HTTP ${status}: ${text}`);
          }
          const json = text ? JSON.parse(text) : null;
          return { data: Array.isArray(json) ? json[0] : json, error: null };
        } catch (err: any) {
          this.logger.error(`Supabase insert error em ${table}: ${err.message}`);
          return { data: null, error: err };
        }
      },
      upsert: async (data: any, onConflictCol = 'email') => {
        try {
          const endpoint = `${this.url}/rest/v1/${table}?on_conflict=${onConflictCol}`;
          this.logger.log(`Supabase REST UPSERT [${table}] Endpoint: ${endpoint}, OnConflict: ${onConflictCol}`);
          const res = await fetch(endpoint, {
            method: 'POST',
            headers: {
              ...headers,
              'Content-Type': 'application/json',
              'Prefer': 'resolution=merge-duplicates,return=representation',
            },
            body: JSON.stringify(data),
          });
          const status = res.status;
          const text = await res.text();
          this.logger.log(`Supabase REST UPSERT [${table}] HTTP Status: ${status}, Response: ${text.substring(0, 300)}`);
          if (!res.ok) {
            this.logger.error(`Supabase UPSERT erro HTTP ${status}: ${text}`);
            throw new Error(`HTTP ${status}: ${text}`);
          }
          const json = text ? JSON.parse(text) : null;
          return { data: Array.isArray(json) ? json[0] : json, error: null };
        } catch (err: any) {
          this.logger.error(`Supabase upsert error em ${table}: ${err.message}`);
          return { data: null, error: err };
        }
      }
    };
  }
}
