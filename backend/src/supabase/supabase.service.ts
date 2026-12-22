import { Injectable, Logger } from '@nestjs/common';

@Injectable()
export class SupabaseService {
  private readonly logger = new Logger(SupabaseService.name);
  private readonly url = process.env.SUPABASE_URL || 'https://apevvfyjnkqyhaxhajun.supabase.co';
  private readonly key = process.env.SUPABASE_SERVICE_ROLE_KEY || process.env.SUPABASE_KEY || process.env.SUPABASE_ANON_KEY || 'sb_publishable_GQXO_AmimwOvDoriJ07JBA__KeJT9vq';

  getUrl() {
    return this.url;
  }

  getKey() {
    return this.key;
  }

  private async safeJson(res: Response): Promise<any> {
    try {
      const text = await res.text();
      if (!text || typeof text !== 'string' || text.trim().length === 0) {
        return null;
      }
      return JSON.parse(text.trim());
    } catch (e: any) {
      this.logger.warn(`Aviso ao converter JSON (supabase.service): ${e.message}`);
      return null;
    }
  }

  from(table: string, userToken?: string) {
    const bearerToken = userToken || process.env.SUPABASE_SERVICE_ROLE_KEY || this.key;
    const headers: Record<string, string> = {
      'apikey': this.key,
      'Authorization': `Bearer ${bearerToken}`,
    };

    return {
      select: async (query = '*') => {
        try {
          const res = await fetch(`${this.url}/rest/v1/${table}?select=${query}`, {
            headers,
          });
          if (!res.ok) throw new Error(await res.text());
          const json = await this.safeJson(res);
          return { data: json, error: null };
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
              ...headers,
              'Content-Type': 'application/json',
              'Prefer': 'return=representation',
            },
            body: JSON.stringify(data),
          });
          if (!res.ok) {
            const errText = await res.text();
            throw new Error(errText);
          }
          const json = await this.safeJson(res);
          return { data: Array.isArray(json) ? json[0] : json, error: null };
        } catch (err: any) {
          this.logger.error(`Supabase insert error on ${table}: ${err.message}`);
          return { data: null, error: err };
        }
      },
      upsert: async (data: any, onConflictCol = 'email') => {
        try {
          const res = await fetch(`${this.url}/rest/v1/${table}?on_conflict=${onConflictCol}`, {
            method: 'POST',
            headers: {
              ...headers,
              'Content-Type': 'application/json',
              'Prefer': 'resolution=merge-duplicates,return=representation',
            },
            body: JSON.stringify(data),
          });
          if (!res.ok) {
            const errText = await res.text();
            throw new Error(errText);
          }
          const json = await this.safeJson(res);
          return { data: Array.isArray(json) ? json[0] : json, error: null };
        } catch (err: any) {
          this.logger.error(`Supabase upsert error on ${table}: ${err.message}`);
          return { data: null, error: err };
        }
      }
    };
  }
}
