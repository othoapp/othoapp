import { Injectable, Logger } from '@nestjs/common';

@Injectable()
export class SupabaseService {
  private readonly logger = new Logger(SupabaseService.name);
  private readonly url = process.env.SUPABASE_URL || 'https://apevvfyjnkqyhaxhajun.supabase.co';
  // PRIORIDADE MÁXIMA PARA A SUPABASE_SERVICE_ROLE_KEY PARA BYPASSAR RLS (ERRO 42501) NO BACKEND
  private readonly key = process.env.SUPABASE_SERVICE_ROLE_KEY || process.env.SUPABASE_KEY || process.env.SUPABASE_ANON_KEY || 'sb_publishable_GQXO_AmimwOvDoriJ07JBA__KeJT9vq';

  getUrl() {
    return this.url;
  }

  getKey() {
    return this.key;
  }

  from(table: string) {
    return {
      select: async (query = '*') => {
        try {
          const res = await fetch(`${this.url}/rest/v1/${table}?select=${query}`, {
            headers: {
              'apikey': this.key,
              'Authorization': `Bearer ${this.key}`,
            },
          });
          if (!res.ok) throw new Error(await res.text());
          return { data: await res.json(), error: null };
        } catch (err: any) {
          this.logger.error(`Supabase select error on ${table}: ${err.message}`);
          return { data: null, error: err };
        }
      },
      insert: async (data: any) => {
        try {
          const res = await fetch(`${this.url}/rest/v1/${table}`, {
            method: 'POST',
            headers: {
              'apikey': this.key,
              'Authorization': `Bearer ${this.key}`,
              'Content-Type': 'application/json',
              'Prefer': 'return=representation',
            },
            body: JSON.stringify(data),
          });
          if (!res.ok) throw new Error(await res.text());
          const json = await res.json();
          return { data: Array.isArray(json) ? json[0] : json, error: null };
        } catch (err: any) {
          this.logger.error(`Supabase insert error on ${table}: ${err.message}`);
          return { data: null, error: err };
        }
      },
      upsert: async (data: any, onConflictCol = 'id') => {
        try {
          const res = await fetch(`${this.url}/rest/v1/${table}?on_conflict=${onConflictCol}`, {
            method: 'POST',
            headers: {
              'apikey': this.key,
              'Authorization': `Bearer ${this.key}`,
              'Content-Type': 'application/json',
              'Prefer': 'resolution=merge-duplicates,return=representation',
            },
            body: JSON.stringify(data),
          });
          if (!res.ok) throw new Error(await res.text());
          const json = await res.json();
          return { data: Array.isArray(json) ? json[0] : json, error: null };
        } catch (err: any) {
          this.logger.error(`Supabase upsert error on ${table}: ${err.message}`);
          return { data: null, error: err };
        }
      }
    };
  }
}
