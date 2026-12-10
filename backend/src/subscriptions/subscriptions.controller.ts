import { Controller, Get, Post, Patch, Body, Param } from '@nestjs/common';
import { SubscriptionsService } from './subscriptions.service';

@Controller('subscriptions')
export class SubscriptionsController {
  constructor(private readonly subscriptionsService: SubscriptionsService) {}

  @Get(':email')
  async getSubscription(@Param('email') email: string) {
    return this.subscriptionsService.getSubscription(email);
  }

  @Post()
  async createSubscription(@Body() body: { email: string; planName: string; monthlyPrice?: number }) {
    return this.subscriptionsService.createSubscription(body.email, body.planName, body.monthlyPrice || 49.90);
  }

  @Patch(':email/plan')
  async changePlan(@Param('email') email: string, @Body() body: { planName: string }) {
    return this.subscriptionsService.changePlan(email, body.planName);
  }

  @Post(':email/cancel')
  async cancel(@Param('email') email: string) {
    return this.subscriptionsService.cancelSubscription(email);
  }

  @Post(':email/reactivate')
  async reactivate(@Param('email') email: string) {
    return this.subscriptionsService.reactivateSubscription(email);
  }
}
