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

  from(table: string, authToken?: string) {
    const bearer = authToken ? `Bearer ${authToken}` : `Bearer ${this.key}`;

    return {
      select: async (query = '*') => {
        try {
          const res = await fetch(`${this.url}/rest/v1/${table}?select=${query}`, {
            headers: {
              'apikey': this.key,
              'Authorization': bearer,
            },
          });
          if (!res.ok) throw new Error(await res.text());
          return { data: await res.json(), error: null };
        } catch (err: any) {
          this.logger.error(`Supabase select error on ${table}: ${err.message}`);
          return { data: null, error: err };
        }
      },
      insert: async (data: any, authTokenOverride?: string) => {
        const activeBearer = authTokenOverride ? `Bearer ${authTokenOverride}` : bearer;
        try {
          const insertRes = await fetch(`${this.url}/rest/v1/${table}`, {
            method: 'POST',
            headers: {
              'apikey': this.key,
              'Authorization': activeBearer,
              'Content-Type': 'application/json',
              'Prefer': 'return=representation',
            },
            body: JSON.stringify(data),
          });
          if (!insertRes.ok) {
            const insertErr = await insertRes.text();
            throw new Error(insertErr);
          }
          const created = await insertRes.json();
          return { data: Array.isArray(created) ? created[0] : created, error: null };
        } catch (err: any) {
          this.logger.error(`Supabase insert error on ${table}: ${err.message}`);
          return { data: null, error: err };
        }
      },
      upsert: async (data: any, authTokenOverride?: string) => {
        const activeBearer = authTokenOverride ? `Bearer ${authTokenOverride}` : bearer;
        try {
          const checkRes = await fetch(`${this.url}/rest/v1/${table}?email=eq.${encodeURIComponent(data.email)}&select=*`, {
            headers: {
              'apikey': this.key,
              'Authorization': activeBearer,
            },
          });
          const checkRows = await checkRes.json();

          if (Array.isArray(checkRows) && checkRows.length > 0) {
            const patchRes = await fetch(`${this.url}/rest/v1/${table}?email=eq.${encodeURIComponent(data.email)}`, {
              method: 'PATCH',
              headers: {
                'apikey': this.key,
                'Authorization': activeBearer,
                'Content-Type': 'application/json',
                'Prefer': 'return=representation',
              },
              body: JSON.stringify(data),
            });
            if (!patchRes.ok) {
              const patchErr = await patchRes.text();
              throw new Error(patchErr);
            }
            const patched = await patchRes.json();
            return { data: Array.isArray(patched) ? patched[0] : patched, error: null };
          } else {
            const insertRes = await fetch(`${this.url}/rest/v1/${table}`, {
              method: 'POST',
              headers: {
                'apikey': this.key,
                'Authorization': activeBearer,
                'Content-Type': 'application/json',
                'Prefer': 'return=representation',
              },
              body: JSON.stringify(data),
            });
            if (!insertRes.ok) {
              const insertErr = await insertRes.text();
              throw new Error(insertErr);
            }
            const created = await insertRes.json();
            return { data: Array.isArray(created) ? created[0] : created, error: null };
          }
        } catch (err: any) {
          this.logger.error(`Supabase upsert error on ${table}: ${err.message}`);
          return { data: null, error: err };
        }
      }
    };
  }
}
