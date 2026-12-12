# Plano de Implementação: Sistema de Gerenciamento de Assinaturas — Otho

Este plano detalha a implementação completa do sistema de assinaturas do Otho (Backend NestJS + Banco de dados PostgreSQL + Frontend Android Jetpack Compose), integrando os planos **Otho Essencial (R$ 49,90/mês)** e **Otho Pro (R$ 79,90/mês)** com gerenciamento real de status, uso, alteração de plano e cancelamento.

## User Review Required

> [!IMPORTANT]
> Verifique se os fluxos de alteração de plano, cancelamento com manutenção de acesso até o fim do ciclo e reativação atendem aos requisitos da sua regra de negócios.

## Open Questions

Nenhuma dúvida pendente. Todos os estados (sem assinatura, ativo, cancelamento agendado, expirado) foram mapeados conforme a especificação.

## Proposed Changes

### Backend (NestJS & PostgreSQL)

#### [MODIFY] [database.service.ts](file:///C:/Users/Keysonreis/Desktop/Otho/backend/src/database/database.service.ts)
- Adicionar criação automática da tabela `user_subscriptions` (`user_email`, `plan_name`, `status`, `monthly_price`, `periodicity`, `next_billing_date`, `usage_percentage`, etc.).

#### [NEW] [subscriptions.module.ts](file:///C:/Users/Keysonreis/Desktop/Otho/backend/src/backend/src/subscriptions/subscriptions.module.ts)
- Módulo NestJS para gerenciamento de assinaturas.

#### [NEW] [subscriptions.controller.ts](file:///C:/Users/Keysonreis/Desktop/Otho/backend/src/backend/src/subscriptions/subscriptions.controller.ts)
- Endpoints REST:
  - `GET /subscriptions/:email`
  - `POST /subscriptions`
  - `PATCH /subscriptions/:email/plan`
  - `POST /subscriptions/:email/cancel`
  - `POST /subscriptions/:email/reactivate`

#### [NEW] [subscriptions.service.ts](file:///C:/Users/Keysonreis/Desktop/Otho/backend/src/backend/src/subscriptions/subscriptions.service.ts)
- Lógica de negócio para assinaturas, cálculo dinâmico de uso com base no armazenamento do usuário (250MB vs 500MB), controle de datas de cobrança e vigência de cancelamento.

---

### Frontend (Android Jetpack Compose)

#### [MODIFY] [Localization.kt](file:///C:/Users/Keysonreis/Desktop/Otho/app/src/main/java/com/app/otho/data/Localization.kt)
- Adicionar strings localizadas (PT, EN, ES) para "Minha assinatura", "Gerencie seu plano", status ("Ativo", "Cancelamento agendado"), "Alterar plano", "Cancelar assinatura", telas de confirmação, etc.

#### [MODIFY] [ProfileScreen.kt](file:///C:/Users/Keysonreis/Desktop/Otho/app/src/main/java/com/app/otho/ui/profile/ProfileScreen.kt)
- Dinamizar a opção de assinatura nas configurações:
  - Se sem assinatura / expirada: "Assine o Otho" / "Desbloqueie os recursos" (abre a tela de planos).
  - Se ativa / cancelamento agendado: "Minha assinatura" / "Gerencie seu plano" (abre a tela "Minha assinatura").
  - Mantém o mesmo ícone de estrelas (`ic_ai_stars`) e posição.

#### [NEW] [MySubscriptionScreen.kt](file:///C:/Users/Keysonreis/Desktop/Otho/app/src/main/java/com/app/otho/ui/profile/MySubscriptionScreen.kt)
- Tela "Minha assinatura":
  - Informações do plano (nome, status badge, preço, periodicidade, próxima cobrança/término).
  - Barra de progresso de uso do plano e texto percentual.
  - Recursos incluídos.
  - Botões "Alterar plano" e "Cancelar assinatura" (ou "Reativar assinatura").

#### [NEW] [ChangePlanScreen.kt](file:///C:/Users/Keysonreis/Desktop/Otho/app/src/main/java/com/app/otho/ui/profile/ChangePlanScreen.kt)
- Tela para alteração de plano (Upgrade/Downgrade) e diálogo/tela de confirmação com novo valor, plano e data de aplicação.

#### [NEW] [CancelSubscriptionScreen.kt](file:///C:/Users/Keysonreis/Desktop/Otho/app/src/main/java/com/app/otho/ui/profile/CancelSubscriptionScreen.kt)
- Tela de confirmação de cancelamento (aviso de não renovação, data limite de acesso, botões "Manter assinatura" e "Confirmar cancelamento").

## Verification Plan

### Automated Tests
- Compilação Gradle do projeto Android e compilação do backend NestJS.

### Manual Verification
- Testar fluxo completo no app:
  1. Verificar estado inicial (Sem assinatura -> "Assine o Otho").
  2. Assinar um plano (Essencial ou Pro) -> verificar mudança para "Minha assinatura".
  3. Acessar "Minha assinatura" -> verificar dados, barra de progresso de uso e benefícios.
  4. Alterar plano -> verificar tela de confirmação e atualização real.
  5. Cancelar assinatura -> verificar status "Cancelamento agendado", data de término e botão "Reativar assinatura".
