import { Injectable, Logger } from '@nestjs/common';
import { GoogleGenerativeAI } from '@google/generative-ai';

export interface ChatResponseData {
  reply: string;
  imageUrl?: string;
  imageBase64?: string;
  type?: 'text' | 'image';
  timestamp: string;
}

@Injectable()
export class ChatService {
  private readonly logger = new Logger(ChatService.name);

  async handleMessage(message: string, imageBase64?: string): Promise<ChatResponseData> {
    const apiKey = process.env.GEMINI_API_KEY || process.env.API_KEY;

    if ((!message || message.trim() === '') && !imageBase64) {
      return {
        reply: 'Por favor, envie uma mensagem válida.',
        timestamp: new Date().toISOString(),
      };
    }

    // Verificar se o pedido é para gerar imagem
    const isImageRequest = this.isImageIntent(message || '', imageBase64);

    if (isImageRequest) {
      this.logger.log(`Detectada solicitação de imagem. O Cloudflare Workers AI foi desativado conforme solicitado.`);
      return {
        reply: 'A geração de imagens via Cloudflare foi removida. Em breve um novo provedor de imagens será integrado!',
        timestamp: new Date().toISOString(),
      };
    }

    // Validação da chave Gemini para chat de texto
    if (!apiKey || apiKey.trim() === '' || apiKey === 'YOUR_GEMINI_API_KEY') {
      this.logger.error('GEMINI_API_KEY não configurada no arquivo .env do backend.');
      return {
        reply: 'A chave da API Gemini não está configurada no servidor backend. Adicione GEMINI_API_KEY no arquivo .env do backend.',
        timestamp: new Date().toISOString(),
      };
    }

    // Fluxo original via SDK oficial do Google Gemini
    const modelsToTry = [
      'gemini-2.5-flash-lite',
      'gemini-2.0-flash',
      'gemini-1.5-flash',
      'gemini-flash-latest',
      'gemini-pro',
    ];

    let lastError: any = null;
    const genAI = new GoogleGenerativeAI(apiKey);

    for (const modelName of modelsToTry) {
      const startTime = Date.now();
      try {
        const model = genAI.getGenerativeModel({ model: modelName });
        const result = await model.generateContent(message);
        const response = await result.response;
        const replyText = response.text();

        if (replyText) {
          const duration = Date.now() - startTime;
          this.logger.log(`Sucesso via SDK (${modelName}) em ${duration}ms`);
          return {
            reply: replyText.trim(),
            type: 'text',
            timestamp: new Date().toISOString(),
          };
        }
      } catch (error: any) {
        lastError = error;
        this.logger.warn(`SDK Gemini falhou com modelo ${modelName}: ${error.message || error}`);
      }
    }

    return {
      reply: this.formatErrorMessage(lastError),
      timestamp: new Date().toISOString(),
    };
  }

  private isImageIntent(message: string, imageBase64?: string): boolean {
    if (imageBase64 && imageBase64.trim().length > 0) {
      return true;
    }
    const lower = message.toLowerCase();
    const keywords = [
      'crie uma imagem', 'gere uma imagem', 'cria uma imagem', 'gera uma imagem',
      'desenhe', 'desenha', 'faça um desenho', 'faça uma foto', 'crie um desenho',
      'crie uma arte', 'crie um logo', 'crie uma ilustração', 'gerar imagem',
      'criar imagem', 'generate image', 'draw', 'create image', 'make a picture',
      'foto de', 'imagem de', 'desenho de', 'ilustração de', 'mude a cor',
      'remova o objeto', 'edite a imagem', 'altere o estilo', 'altere a imagem',
      'adicione na imagem', 'mude o fundo', 'remova da imagem', 'imagem', 'desenho',
      'paisagem', 'foto', 'arte', 'logo', 'carro', 'ilustracao', 'ilustração',
      'opção a', 'opção b', 'opção c', 'opção d', 'opcao a', 'opcao b', 'opcao c', 'opcao d'
    ];
    return keywords.some(kw => lower.includes(kw));
  }

  private formatErrorMessage(error: any): string {
    if (!error) {
      return 'Não foi possível obter resposta da IA neste momento. Tente novamente.';
    }

    const status = error.status || error.code;
    const msg = error.message || '';

    this.logger.error('Erro detalhado Gemini API:', { status, msg, error });

    if (status === 401 || status === 403 || msg.includes('API_KEY_INVALID') || msg.includes('API key not valid') || msg.includes('unauthorized')) {
      return 'Chave de API Gemini inválida ou sem permissões. Verifique as credenciais no servidor backend.';
    }

    if (status === 429 || msg.includes('RESOURCE_EXHAUSTED') || msg.includes('quota')) {
      return 'O limite de cota da API Gemini foi atingido. Aguarde alguns instantes e tente novamente.';
    }

    return 'Não foi possível se comunicar com a IA Otho no momento. Verifique a chave de API e a conexão com o servidor backend.';
  }
}
