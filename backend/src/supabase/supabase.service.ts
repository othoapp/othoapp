import { Injectable, Logger } from '@nestjs/common';
import { createClient, SupabaseClient } from '@supabase/supabase-js';

@Injectable()
export class SupabaseService {
  private readonly logger = new Logger(SupabaseService.name);
  private supabase: SupabaseClient;

  constructor() {
    const supabaseUrl = process.env.SUPABASE_URL || 'https://apevvfyjnkqyhaxhajun.supabase.co';
    const supabaseKey = process.env.SUPABASE_KEY || process.env.SUPABASE_ANON_KEY || 'sb_publishable_GQXO_AmimwOvDoriJ07JBA__KeJT9vq';

    this.supabase = createClient(supabaseUrl, supabaseKey);
    this.logger.log(`Supabase inicializado em: ${supabaseUrl}`);
  }

  getClient(): SupabaseClient {
    return this.supabase;
  }
}
