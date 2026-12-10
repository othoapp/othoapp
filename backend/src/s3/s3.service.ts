import { Injectable, Logger } from '@nestjs/common';
import { S3Client, PutObjectCommand, DeleteObjectCommand, HeadObjectCommand } from '@aws-sdk/client-s3';
import { getSignedUrl } from '@aws-sdk/s3-request-presigner';
import { GetObjectCommand } from '@aws-sdk/client-s3';

@Injectable()
export class S3StorageService {
  private readonly logger = new Logger(S3StorageService.name);
  private s3Client: S3Client | null = null;
  private bucketName: string = 'otho-storage';

  constructor() {
    this.initClient();
  }

  private initClient() {
    try {
      const accessKeyId = (process.env.R2_ACCESS_KEY_ID || process.env.AWS_ACCESS_KEY_ID || '').trim();
      const secretAccessKey = (process.env.R2_SECRET_ACCESS_KEY || process.env.AWS_SImplementação do gerenciamento de assinaturas — Otho

                                                                                    Implemente o sistema de gerenciamento de assinaturas do Otho, respeitando integralmente o design atual do aplicativo, sem modificar componentes, cores, tipografia, espaçamentos ou identidade visual que não estejam relacionados a essa funcionalidade.

                                                                                    1. Configurações — antes da assinatura

                                                                                    Enquanto o usuário não possuir uma assinatura ativa, exiba a opção exatamente como está atualmente:

                                                                                    - Título: Assine o Otho
                                                                                    - Subtítulo: Desbloqueie os recursos
                                                                                    - Ícone: Estrelas atual do Otho.

                                                                                    Ao clicar nessa opção, abrir a tela de contratação contendo os planos:

                                                                                    - Otho Essencial — R$ 49,90/mês.
                                                                                    - Otho Pro — R$ 79,90/mês.

                                                                                    Preserve o layout atual dos cartões de planos e seus respectivos benefícios.

                                                                                    2. Configurações — depois da assinatura

                                                                                    Assim que a contratação de um plano for confirmada pelo provedor de pagamentos, altere automaticamente o conteúdo da opção nas configurações:

                                                                                    - Título: Minha assinatura
                                                                                    - Subtítulo: Gerencie seu plano
                                                                                    - Ícone: O mesmo ícone de estrelas utilizado anteriormente.

                                                                                    IMPORTANTE:

                                                                                    - Não altere o ícone.
                                                                                    - Não altere as cores.
                                                                                    - Não altere o tamanho dos componentes.
                                                                                    - Não altere a posição da opção.
                                                                                    - Não crie um novo cartão.
                                                                                    - Apenas substitua o título e o subtítulo.

                                                                                    3. Tela Minha assinatura

                                                                                    Ao clicar em Minha assinatura, abra uma tela própria para gerenciamento do plano contratado.

                                                                                    A tela deve apresentar:

                                                                                    Informações da assinatura

                                                                                    - Nome do plano contratado.
                                                                                    - Status da assinatura.
                                                                                    - Valor mensal.
                                                                                    - Periodicidade da cobrança.
                                                                                    - Data da próxima cobrança.

                                                                                    Uso do plano

                                                                                    Exiba uma única barra de progresso com a porcentagem geral de utilização dos recursos de inteligência artificial do Otho.

                                                                                    Exemplo:

                                                                                    - Utilização atual: 65%.
                                                                                    - Barra visual preenchida proporcionalmente.
                                                                                    - Texto: "65% do plano utilizado neste ciclo."

                                                                                    A porcentagem deve ser calculada com base no consumo real da IA e no limite de utilização definido para o plano contratado.

                                                                                    Não separar o consumo por bate-papo, criação de imagens ou outros recursos. Mostrar somente uma porcentagem geral.

                                                                                    A utilização deve ser atualizada automaticamente e respeitar o ciclo de cobrança.

                                                                                    Benefícios do plano

                                                                                    Apresente os recursos incluídos no plano contratado.

                                                                                    Otho Essencial:

                                                                                    - Bate-papo.
                                                                                    - Criação de imagens.
                                                                                    - 250 MB de armazenamento.

                                                                                    Otho Pro:

                                                                                    - Tudo do Otho Essencial.
                                                                                    - 500 MB de armazenamento.
                                                                                    - Limites maiores.

                                                                                    Ações de gerenciamento

                                                                                    Disponibilize duas opções:

                                                                                    1. Alterar plano
                                                                                    2. Cancelar assinatura

                                                                                    4. Funcionalidade Alterar plano

                                                                                    Ao clicar em Alterar plano, abra uma tela apresentando os planos Otho Essencial e Otho Pro.

                                                                                    Identifique claramente qual é o plano atual do usuário.

                                                                                    Permita:

                                                                                    - Upgrade do Otho Essencial para Otho Pro.
                                                                                    - Downgrade do Otho Pro para Otho Essencial.

                                                                                    Antes de concluir a alteração, apresente uma tela de confirmação contendo:

                                                                                    - Plano atual.
                                                                                    - Novo plano escolhido.
                                                                                    - Novo valor mensal.
                                                                                    - Data em que a alteração será aplicada.
                                                                                    - Informações sobre possíveis ajustes na cobrança.

                                                                                    A alteração só deve ser efetivada após a confirmação e processamento correto pelo provedor de pagamentos.

                                                                                    Não altere apenas o plano exibido visualmente sem atualizar a assinatura real.

                                                                                    5. Funcionalidade Cancelar assinatura

                                                                                    Ao clicar em Cancelar assinatura, abra uma tela de confirmação.

                                                                                    Apresente:

                                                                                    - Nome do plano atual.
                                                                                    - Aviso de que a assinatura não será renovada.
                                                                                    - Data até quando o usuário continuará tendo acesso.
                                                                                    - Botão para manter a assinatura.
                                                                                    - Botão para confirmar o cancelamento.

                                                                                    Não encerre o acesso imediatamente após a solicitação de cancelamento.

                                                                                    O usuário deve continuar utilizando os recursos contratados até o término do período já pago.

                                                                                    6. Depois de confirmar o cancelamento

                                                                                    Enquanto o período contratado ainda estiver vigente:

                                                                                    - A opção nas configurações continuará sendo Minha assinatura.
                                                                                    - O status deverá ser Cancelamento agendado.
                                                                                    - Mostrar a data de encerramento do acesso.
                                                                                    - Continuar exibindo o consumo percentual do plano.
                                                                                    - Disponibilizar a opção Reativar assinatura.

                                                                                    Quando o período contratado terminar:

                                                                                    - Encerrar o acesso aos recursos pagos.
                                                                                    - Atualizar o estado da assinatura.
                                                                                    - Alterar automaticamente a opção das configurações para:
                                                                                      - Título: Assine o Otho.
                                                                                      - Subtítulo: Desbloqueie os recursos.
                                                                                    - Manter o mesmo ícone de estrelas e o mesmo design original.

                                                                                    Não existe plano gratuito no Otho. Após o encerramento da assinatura, o usuário deverá contratar novamente um dos planos pagos para utilizar os recursos disponíveis.

                                                                                    7. Integração e sincronização

                                                                                    Implemente a funcionalidade integrada ao sistema de autenticação, banco de dados e provedor de pagamentos já utilizados pelo Otho.

                                                                                    Requisitos:

                                                                                    - Identificar a assinatura vinculada ao usuário autenticado.
                                                                                    - Registrar o plano contratado.
                                                                                    - Sincronizar pagamentos e alterações de assinatura.
                                                                                    - Utilizar webhooks para atualizar os estados da assinatura.
                                                                                    - Controlar corretamente as datas de cobrança e encerramento.
                                                                                    - Atualizar a interface automaticamente conforme o estado real da assinatura.
                                                                                    - Evitar cobranças duplicadas.
                                                                                    - Garantir que o usuário não consiga acessar recursos pagos após o encerramento do período contratado.
                                                                                    - Não confiar exclusivamente no estado visual do aplicativo para validar uma assinatura.

                                                                                    8. Estados da assinatura

                                                                                    Trabalhe com os seguintes estados:

                                                                                    - Sem assinatura: exibir Assine o Otho.
                                                                                    - Assinatura ativa: exibir Minha assinatura.
                                                                                    - Cancelamento agendado: exibir Minha assinatura.
                                                                                    - Assinatura encerrada: exibir Assine o Otho.
                                                                                    - Pagamento pendente: apresentar o estado correspondente e as instruções para regularização.

                                                                                    9. Regras finais

                                                                                    - O Otho possui somente planos pagos.
                                                                                    - Não criar plano gratuito.
                                                                                    - Não modificar o design original das configurações.
                                                                                    - Não alterar o ícone de estrelas.
                                                                                    - Não criar uma segunda opção de assinatura.
                                                                                    - A opção deve mudar automaticamente conforme o estado real da assinatura.
                                                                                    - O gerenciamento, alteração e cancelamento devem funcionar de verdade, não apenas como elementos visuais.
                                                                                    - Preservar todas as funcionalidades existentes do Otho.

                                                                                    Antes de implementar, analise a estrutura atual do projeto, identifique o sistema de pagamentos e o banco de dados já utilizados e integre a funcionalidade à arquitetura existente, sem recriar ou substituir sistemas que já funcionam.Implementação do gerenciamento de assinaturas — Otho

                                                                                                                                                                                                                                                                                                                             Implemente o sistema de gerenciamento de assinaturas do Otho, respeitando integralmente o design atual do aplicativo, sem modificar componentes, cores, tipografia, espaçamentos ou identidade visual que não estejam relacionados a essa funcionalidade.

                                                                                                                                                                                                                                                                                                                             1. Configurações — antes da assinatura

                                                                                                                                                                                                                                                                                                                             Enquanto o usuário não possuir uma assinatura ativa, exiba a opção exatamente como está atualmente:

                                                                                                                                                                                                                                                                                                                             - Título: Assine o Otho
                                                                                                                                                                                                                                                                                                                             - Subtítulo: Desbloqueie os recursos
                                                                                                                                                                                                                                                                                                                             - Ícone: Estrelas atual do Otho.

                                                                                                                                                                                                                                                                                                                             Ao clicar nessa opção, abrir a tela de contratação contendo os planos:

                                                                                                                                                                                                                                                                                                                             - Otho Essencial — R$ 49,90/mês.
                                                                                                                                                                                                                                                                                                                             - Otho Pro — R$ 79,90/mês.

                                                                                                                                                                                                                                                                                                                             Preserve o layout atual dos cartões de planos e seus respectivos benefícios.

                                                                                                                                                                                                                                                                                                                             2. Configurações — depois da assinatura

                                                                                                                                                                                                                                                                                                                             Assim que a contratação de um plano for confirmada pelo provedor de pagamentos, altere automaticamente o conteúdo da opção nas configurações:

                                                                                                                                                                                                                                                                                                                             - Título: Minha assinatura
                                                                                                                                                                                                                                                                                                                             - Subtítulo: Gerencie seu plano
                                                                                                                                                                                                                                                                                                                             - Ícone: O mesmo ícone de estrelas utilizado anteriormente.

                                                                                                                                                                                                                                                                                                                             IMPORTANTE:

                                                                                                                                                                                                                                                                                                                             - Não altere o ícone.
                                                                                                                                                                                                                                                                                                                             - Não altere as cores.
                                                                                                                                                                                                                                                                                                                             - Não altere o tamanho dos componentes.
                                                                                                                                                                                                                                                                                                                             - Não altere a posição da opção.
                                                                                                                                                                                                                                                                                                                             - Não crie um novo cartão.
                                                                                                                                                                                                                                                                                                                             - Apenas substitua o título e o subtítulo.

                                                                                                                                                                                                                                                                                                                             3. Tela Minha assinatura

                                                                                                                                                                                                                                                                                                                             Ao clicar em Minha assinatura, abra uma tela própria para gerenciamento do plano contratado.

                                                                                                                                                                                                                                                                                                                             A tela deve apresentar:

                                                                                                                                                                                                                                                                                                                             Informações da assinatura

                                                                                                                                                                                                                                                                                                                             - Nome do plano contratado.
                                                                                                                                                                                                                                                                                                                             - Status da assinatura.
                                                                                                                                                                                                                                                                                                                             - Valor mensal.
                                                                                                                                                                                                                                                                                                                             - Periodicidade da cobrança.
                                                                                                                                                                                                                                                                                                                             - Data da próxima cobrança.

                                                                                                                                                                                                                                                                                                                             Uso do plano

                                                                                                                                                                                                                                                                                                                             Exiba uma única barra de progresso com a porcentagem geral de utilização dos recursos de inteligência artificial do Otho.

                                                                                                                                                                                                                                                                                                                             Exemplo:

                                                                                                                                                                                                                                                                                                                             - Utilização atual: 65%.
                                                                                                                                                                                                                                                                                                                             - Barra visual preenchida proporcionalmente.
                                                                                                                                                                                                                                                                                                                             - Texto: "65% do plano utilizado neste ciclo."

                                                                                                                                                                                                                                                                                                                             A porcentagem deve ser calculada com base no consumo real da IA e no limite de utilização definido para o plano contratado.

                                                                                                                                                                                                                                                                                                                             Não separar o consumo por bate-papo, criação de imagens ou outros recursos. Mostrar somente uma porcentagem geral.

                                                                                                                                                                                                                                                                                                                             A utilização deve ser atualizada automaticamente e respeitar o ciclo de cobrança.

                                                                                                                                                                                                                                                                                                                             Benefícios do plano

                                                                                                                                                                                                                                                                                                                             Apresente os recursos incluídos no plano contratado.

                                                                                                                                                                                                                                                                                                                             Otho Essencial:

                                                                                                                                                                                                                                                                                                                             - Bate-papo.
                                                                                                                                                                                                                                                                                                                             - Criação de imagens.
                                                                                                                                                                                                                                                                                                                             - 250 MB de armazenamento.

                                                                                                                                                                                                                                                                                                                             Otho Pro:

                                                                                                                                                                                                                                                                                                                             - Tudo do Otho Essencial.
                                                                                                                                                                                                                                                                                                                             - 500 MB de armazenamento.
                                                                                                                                                                                                                                                                                                                             - Limites maiores.

                                                                                                                                                                                                                                                                                                                             Ações de gerenciamento

                                                                                                                                                                                                                                                                                                                             Disponibilize duas opções:

                                                                                                                                                                                                                                                                                                                             1. Alterar plano
                                                                                                                                                                                                                                                                                                                             2. Cancelar assinatura

                                                                                                                                                                                                                                                                                                                             4. Funcionalidade Alterar plano

                                                                                                                                                                                                                                                                                                                             Ao clicar em Alterar plano, abra uma tela apresentando os planos Otho Essencial e Otho Pro.

                                                                                                                                                                                                                                                                                                                             Identifique claramente qual é o plano atual do usuário.

                                                                                                                                                                                                                                                                                                                             Permita:

                                                                                                                                                                                                                                                                                                                             - Upgrade do Otho Essencial para Otho Pro.
                                                                                                                                                                                                                                                                                                                             - Downgrade do Otho Pro para Otho Essencial.

                                                                                                                                                                                                                                                                                                                             Antes de concluir a alteração, apresente uma tela de confirmação contendo:

                                                                                                                                                                                                                                                                                                                             - Plano atual.
                                                                                                                                                                                                                                                                                                                             - Novo plano escolhido.
                                                                                                                                                                                                                                                                                                                             - Novo valor mensal.
                                                                                                                                                                                                                                                                                                                             - Data em que a alteração será aplicada.
                                                                                                                                                                                                                                                                                                                             - Informações sobre possíveis ajustes na cobrança.

                                                                                                                                                                                                                                                                                                                             A alteração só deve ser efetivada após a confirmação e processamento correto pelo provedor de pagamentos.

                                                                                                                                                                                                                                                                                                                             Não altere apenas o plano exibido visualmente sem atualizar a assinatura real.

                                                                                                                                                                                                                                                                                                                             5. Funcionalidade Cancelar assinatura

                                                                                                                                                                                                                                                                                                                             Ao clicar em Cancelar assinatura, abra uma tela de confirmação.

                                                                                                                                                                                                                                                                                                                             Apresente:

                                                                                                                                                                                                                                                                                                                             - Nome do plano atual.
                                                                                                                                                                                                                                                                                                                             - Aviso de que a assinatura não será renovada.
                                                                                                                                                                                                                                                                                                                             - Data até quando o usuário continuará tendo acesso.
                                                                                                                                                                                                                                                                                                                             - Botão para manter a assinatura.
                                                                                                                                                                                                                                                                                                                             - Botão para confirmar o cancelamento.

                                                                                                                                                                                                                                                                                                                             Não encerre o acesso imediatamente após a solicitação de cancelamento.

                                                                                                                                                                                                                                                                                                                             O usuário deve continuar utilizando os recursos contratados até o término do período já pago.

                                                                                                                                                                                                                                                                                                                             6. Depois de confirmar o cancelamento

                                                                                                                                                                                                                                                                                                                             Enquanto o período contratado ainda estiver vigente:

                                                                                                                                                                                                                                                                                                                             - A opção nas configurações continuará sendo Minha assinatura.
                                                                                                                                                                                                                                                                                                                             - O status deverá ser Cancelamento agendado.
                                                                                                                                                                                                                                                                                                                             - Mostrar a data de encerramento do acesso.
                                                                                                                                                                                                                                                                                                                             - Continuar exibindo o consumo percentual do plano.
                                                                                                                                                                                                                                                                                                                             - Disponibilizar a opção Reativar assinatura.

                                                                                                                                                                                                                                                                                                                             Quando o período contratado terminar:

                                                                                                                                                                                                                                                                                                                             - Encerrar o acesso aos recursos pagos.
                                                                                                                                                                                                                                                                                                                             - Atualizar o estado da assinatura.
                                                                                                                                                                                                                                                                                                                             - Alterar automaticamente a opção das configurações para:
                                                                                                                                                                                                                                                                                                                               - Título: Assine o Otho.
                                                                                                                                                                                                                                                                                                                               - Subtítulo: Desbloqueie os recursos.
                                                                                                                                                                                                                                                                                                                             - Manter o mesmo ícone de estrelas e o mesmo design original.

                                                                                                                                                                                                                                                                                                                             Não existe plano gratuito no Otho. Após o encerramento da assinatura, o usuário deverá contratar novamente um dos planos pagos para utilizar os recursos disponíveis.

                                                                                                                                                                                                                                                                                                                             7. Integração e sincronização

                                                                                                                                                                                                                                                                                                                             Implemente a funcionalidade integrada ao sistema de autenticação, banco de dados e provedor de pagamentos já utilizados pelo Otho.

                                                                                                                                                                                                                                                                                                                             Requisitos:

                                                                                                                                                                                                                                                                                                                             - Identificar a assinatura vinculada ao usuário autenticado.
                                                                                                                                                                                                                                                                                                                             - Registrar o plano contratado.
                                                                                                                                                                                                                                                                                                                             - Sincronizar pagamentos e alterações de assinatura.
                                                                                                                                                                                                                                                                                                                             - Utilizar webhooks para atualizar os estados da assinatura.
                                                                                                                                                                                                                                                                                                                             - Controlar corretamente as datas de cobrança e encerramento.
                                                                                                                                                                                                                                                                                                                             - Atualizar a interface automaticamente conforme o estado real da assinatura.
                                                                                                                                                                                                                                                                                                                             - Evitar cobranças duplicadas.
                                                                                                                                                                                                                                                                                                                             - Garantir que o usuário não consiga acessar recursos pagos após o encerramento do período contratado.
                                                                                                                                                                                                                                                                                                                             - Não confiar exclusivamente no estado visual do aplicativo para validar uma assinatura.

                                                                                                                                                                                                                                                                                                                             8. Estados da assinatura

                                                                                                                                                                                                                                                                                                                             Trabalhe com os seguintes estados:

                                                                                                                                                                                                                                                                                                                             - Sem assinatura: exibir Assine o Otho.
                                                                                                                                                                                                                                                                                                                             - Assinatura ativa: exibir Minha assinatura.
                                                                                                                                                                                                                                                                                                                             - Cancelamento agendado: exibir Minha assinatura.
                                                                                                                                                                                                                                                                                                                             - Assinatura encerrada: exibir Assine o Otho.
                                                                                                                                                                                                                                                                                                                             - Pagamento pendente: apresentar o estado correspondente e as instruções para regularização.

                                                                                                                                                                                                                                                                                                                             9. Regras finais

                                                                                                                                                                                                                                                                                                                             - O Otho possui somente planos pagos.
                                                                                                                                                                                                                                                                                                                             - Não criar plano gratuito.
                                                                                                                                                                                                                                                                                                                             - Não modificar o design original das configurações.
                                                                                                                                                                                                                                                                                                                             - Não alterar o ícone de estrelas.
                                                                                                                                                                                                                                                                                                                             - Não criar uma segunda opção de assinatura.
                                                                                                                                                                                                                                                                                                                             - A opção deve mudar automaticamente conforme o estado real da assinatura.
                                                                                                                                                                                                                                                                                                                             - O gerenciamento, alteração e cancelamento devem funcionar de verdade, não apenas como elementos visuais.
                                                                                                                                                                                                                                                                                                                             - Preservar todas as funcionalidades existentes do Otho.

                                                                                                                                                                                                                                                                                                                             Antes de implementar, analise a estrutura atual do projeto, identifique o sistema de pagamentos e o banco de dados já utilizados e integre a funcionalidade à arquitetura existente, sem recriar ou substituir sistemas que já funcionam.ECRET_ACCESS_KEY || '').trim();
      const r2AccountId = (process.env.R2_ACCOUNT_ID || '').trim();
      let endpointEnv = (process.env.R2_ENDPOINT || process.env.AWS_S3_ENDPOINT || '').trim();

      let endpoint = '';
      if (r2AccountId) {
        endpoint = `https://${r2AccountId}.r2.cloudflarestorage.com`;
      } else if (endpointEnv) {
        endpoint = endpointEnv.replace(/\/+$/, '');
        if (endpoint.includes('.r2.cloudflarestorage.com')) {
          endpoint = endpoint.split('.r2.cloudflarestorage.com')[0] + '.r2.cloudflarestorage.com';
        }
      }

      const envBucket = (process.env.R2_BUCKET_NAME || process.env.AWS_S3_BUCKET_NAME || 'otho-storage').trim();
      this.bucketName = envBucket || 'otho-storage';

      if (!accessKeyId || !secretAccessKey || !endpoint) {
        this.logger.error(
          `CRITICAL: Cloudflare R2 credentials or Endpoint missing in Render env vars. ` +
          `HasAccessKey: ${!!accessKeyId}, HasSecretKey: ${!!secretAccessKey}, HasEndpoint: ${!!endpoint}`
        );
        this.s3Client = null;
        return;
      }

      this.s3Client = new S3Client({
        region: 'auto',
        credentials: {
          accessKeyId,
          secretAccessKey,
        },
        endpoint,
        forcePathStyle: true,
        requestChecksumCalculation: 'WHEN_REQUIRED',
        responseChecksumValidation: 'WHEN_REQUIRED',
      });

      this.logger.log(`Cloudflare R2 S3Client initialized successfully -> Bucket: "${this.bucketName}", Endpoint: "${endpoint}"`);
    } catch (err: any) {
      this.logger.error(`Critical error in S3StorageService initClient: ${err.message}`, err.stack);
      this.s3Client = null;
    }
  }

  public getBucketName(): string {
    return this.bucketName;
  }

  private ensureClient() {
    if (!this.s3Client) {
      this.initClient();
    }
    if (!this.s3Client) {
      throw new Error('S3Client não inicializado. Verifique se as variáveis R2_ACCOUNT_ID, R2_ACCESS_KEY_ID e R2_SECRET_ACCESS_KEY estão configuradas corretamente no Render.');
    }
  }

  private cleanObjectKey(key: string): string {
    if (!key) return '';
    let clean = key.trim();
    if (clean.includes('.r2.cloudflarestorage.com/')) {
      clean = clean.split('.r2.cloudflarestorage.com/')[1];
    } else if (clean.includes('.r2.dev/')) {
      clean = clean.split('.r2.dev/')[1];
    } else if (clean.startsWith('http://') || clean.startsWith('https://')) {
      const parts = clean.split('/');
      if (parts.length > 3) {
        clean = parts.slice(3).join('/');
      }
    }
    return clean.replace(/^\/+/, '');
  }

  public async uploadBuffer(buffer: Buffer, objectKey: string, contentType: string = 'application/octet-stream'): Promise<string> {
    this.ensureClient();

    if (!buffer || buffer.length === 0) {
      throw new Error('Upload buffer is empty or invalid.');
    }

    const cleanBucket = (this.bucketName || 'otho-storage').trim();
    const cleanKey = this.cleanObjectKey(objectKey);
    const type = (contentType || 'application/octet-stream').trim();

    if (!cleanBucket || !cleanKey) {
      throw new Error('Invalid bucket or objectKey for R2 upload.');
    }

    this.logger.log(`Uploading to Cloudflare R2 -> Bucket: "${cleanBucket}", Key: "${cleanKey}", ContentType: "${type}", Size: ${buffer.length} bytes`);

    await this.s3Client!.send(
      new PutObjectCommand({
        Bucket: cleanBucket,
        Key: cleanKey,
        Body: buffer,
        ContentType: type,
      })
    );

    const publicUrlBase = (process.env.R2_PUBLIC_URL || '').trim();
    const fileUrl = publicUrlBase ? `${publicUrlBase.replace(/\/+$/, '')}/${cleanKey}` : `https://${cleanBucket}.r2.cloudflarestorage.com/${cleanKey}`;

    this.logger.log(`Cloudflare R2 upload successful. File URL: ${fileUrl}`);
    return fileUrl;
  }

  public async uploadBase64(base64Data: string, folder: string, fileName: string): Promise<string> {
    if (!base64Data) {
      throw new Error('Base64 data is empty.');
    }

    if (base64Data.startsWith('http://') || base64Data.startsWith('https://')) {
      return base64Data;
    }

    const rawB64 = base64Data.includes(',') ? base64Data.split(',')[1] : base64Data;
    const cleanBase64 = rawB64.replace(/[^A-Za-z0-9+/=]/g, '');

    if (cleanBase64.length < 10) {
      throw new Error('Invalid base64 string length.');
    }

    const buffer = Buffer.from(cleanBase64, 'base64');
    if (buffer.length === 0) {
      throw new Error('Generated buffer from base64 is empty.');
    }

    const safeFolder = (folder || 'general').replace(/[^a-zA-Z0-9_/]/g, '_');
    const safeName = (fileName || `file_${Date.now()}`).replace(/[^a-zA-Z0-9._-]/g, '_');
    const objectKey = `${safeFolder}/${Date.now()}_${safeName}`;

    let contentType = 'application/octet-stream';
    if (base64Data.startsWith('data:image/png')) contentType = 'image/png';
    else if (base64Data.startsWith('data:image/webp')) contentType = 'image/webp';
    else if (base64Data.startsWith('data:application/pdf')) contentType = 'application/pdf';
    else if (base64Data.startsWith('data:image/')) contentType = 'image/jpeg';
    else if (safeName.endsWith('.png')) contentType = 'image/png';
    else if (safeName.endsWith('.pdf')) contentType = 'application/pdf';
    else if (safeName.endsWith('.jpg') || safeName.endsWith('.jpeg')) contentType = 'image/jpeg';
    else if (safeName.endsWith('.docx')) contentType = 'application/vnd.openxmlformats-officedocument.wordprocessingml.document';
    else if (safeName.endsWith('.xlsx')) contentType = 'application/vnd.openxmlformats-officedocument.spreadsheetml.sheet';

    return await this.uploadBuffer(buffer, objectKey, contentType);
  }

  public async deleteObject(objectKey: string): Promise<boolean> {
    this.ensureClient();
    const cleanKey = this.cleanObjectKey(objectKey);
    if (!cleanKey) return false;

    try {
      this.logger.log(`Deleting object from Cloudflare R2 -> Bucket: "${this.bucketName}", Key: "${cleanKey}"`);
      await this.s3Client!.send(
        new DeleteObjectCommand({
          Bucket: (this.bucketName || 'otho-storage').trim(),
          Key: cleanKey,
        })
      );
      this.logger.log(`Object successfully deleted from Cloudflare R2: ${cleanKey}`);
      return true;
    } catch (err: any) {
      this.logger.error(`Error deleting object from Cloudflare R2 (${objectKey}): code=${err.name || err.Code}, message=${err.message}`);
      return false;
    }
  }

  public async objectExists(objectKey: string): Promise<boolean> {
    this.ensureClient();
    const cleanKey = this.cleanObjectKey(objectKey);
    if (!cleanKey) return false;
    try {
      await this.s3Client!.send(
        new HeadObjectCommand({
          Bucket: (this.bucketName || 'otho-storage').trim(),
          Key: cleanKey,
        })
      );
      return true;
    } catch (e) {
      return false;
    }
  }

  public async getObjectSize(objectKey: string): Promise<number | null> {
    this.ensureClient();
    const cleanKey = this.cleanObjectKey(objectKey);
    if (!cleanKey) return null;
    try {
      const head = await this.s3Client!.send(
        new HeadObjectCommand({
          Bucket: (this.bucketName || 'otho-storage').trim(),
          Key: cleanKey,
        })
      );
      return head.ContentLength ?? null;
    } catch (e) {
      return null;
    }
  }

  public async getSignedUrlForObject(objectKey: string, expiresInSeconds: number = 3600): Promise<string | null> {
    this.ensureClient();
    const cleanKey = this.cleanObjectKey(objectKey);
    if (!cleanKey) return null;
    try {
      const command = new GetObjectCommand({
        Bucket: (this.bucketName || 'otho-storage').trim(),
        Key: cleanKey,
      });
      const url = await getSignedUrl(this.s3Client!, command, { expiresIn: expiresInSeconds });
      return url;
    } catch (err: any) {
      this.logger.error(`Error generating signed URL for (${objectKey}): ${err.message}`);
      return null;
    }
  }
}
