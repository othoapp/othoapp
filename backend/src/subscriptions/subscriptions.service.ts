import { Injectable, Logger } from '@nestjs/common';
import { DatabaseService } from '../database/database.service';
import * as crypto from 'crypto';

@Injectable()
export class SubscriptionsService {
  private readonly logger = new Logger(SubscriptionsService.name);

  constructor(private readonly databaseService: DatabaseService) {}

  async getSubscription(email: string) {
    if (!email) return { status: 'none' };
    try {
      const res = await this.databaseService.query(
        `SELECT id, user_email as "userEmail", plan_name as "planName", status, monthly_price as "monthlyPrice", periodicity, next_billing_date as "nextBillingDate", usage_percentage as "usagePercentage", created_at as "createdAt"
         FROM user_subscriptions WHERE user_email = $1`,
        [email]
      );
      if (res.rows.length === 0) {
        return { status: 'none' };
      }
      const sub = res.rows[0];

      const limitBytes = sub.planName === 'Otho Pro' ? 500 * 1024 * 1024 : 250 * 1024 * 1024;

      const usageRes = await this.databaseService.query(
        `SELECT COALESCE(SUM(file_size), 0) as total_size FROM library_files WHERE user_id = $1`,
        [this.emailToUuid(email)]
      );
      const usedBytes = Number(usageRes.rows[0]?.total_size || 0);
      let percentage = Math.round((usedBytes / limitBytes) * 100);
      if (percentage > 100) percentage = 100;
      if (percentage < 1 && usedBytes > 0) percentage = 1;

      sub.usagePercentage = percentage;

      return sub;
    } catch (error: any) {
      this.logger.error(`Erro ao buscar assinatura para ${email}: ${error.message}`);
      return { status: 'none' };
    }
  }

  async createSubscription(email: string, planName: string, monthlyPrice: number) {
    if (!email) throw new Error('E-mail obrigatório');
    const price = planName === 'Otho Pro' ? 79.90 : 49.90;
    const name = planName === 'Otho Pro' ? 'Otho Pro' : 'Otho Essencial';

    await this.databaseService.query(
      `INSERT INTO user_subscriptions (user_email, plan_name, status, monthly_price, periodicity, next_billing_date)
       VALUES ($1, $2, 'active', $3, 'Mensal', NOW() + INTERVAL '1 month')
       ON CONFLICT (user_email)
       DO UPDATE SET plan_name = $2, status = 'active', monthly_price = $3, next_billing_date = NOW() + INTERVAL '1 month', updated_at = NOW()`,
      [email, name, price]
    );

    return this.getSubscription(email);
  }

  async changePlan(email: string, newPlanName: string) {
    const price = newPlanName === 'Otho Pro' ? 79.90 : 49.90;
    const name = newPlanName === 'Otho Pro' ? 'Otho Pro' : 'Otho Essencial';

    await this.databaseService.query(
      `UPDATE user_subscriptions SET plan_name = $1, monthly_price = $2, updated_at = NOW() WHERE user_email = $3`,
      [name, price, email]
    );

    return this.getSubscription(email);
  }

  async cancelSubscription(email: string) {
    await this.databaseService.query(
      `UPDATE user_subscriptions SET status = 'scheduled_cancellation', updated_at = NOW() WHERE user_email = $1`,
      [email]
    );
    return this.getSubscription(email);
  }

  async reactivateSubscription(email: string) {
    await this.databaseService.query(
      `UPDATE user_subscriptions SET status = 'active', updated_at = NOW() WHERE user_email = $1`,
      [email]
    );
    return this.getSubscription(email);
  }

  private emailToUuid(email: string): string {
    const hash = crypto.createHash('md5').update(email || 'default@email.com').digest('hex');
    return `${hash.substring(0,8)}-${hash.substring(8,12)}-${hash.substring(12,16)}-${hash.substring(16,20)}-${hash.substring(20,32)}`;
  }
}
