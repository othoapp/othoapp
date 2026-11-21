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

    // Verificar se o pedido é para gerar ou editar imagem
    const isImageRequest = this.isImageIntent(message || '', imageBase64);

    if (isImageRequest) {
      this.logger.log(`Detectada solicitação de imagem. Aguardando novo provedor de imagens.`);
      return {
        reply: 'A integração com o Cloudflare foi removida. O novo provedor de imagens está sendo configurado e em breve estará disponível!',
        timestamp: new Date().toISOString(),
      };
    }

    // Validação da chave Gemini para chat de texto
    if (!apiKey || apiKey.trim() === '' || apiKey === 'YOUR_GEMINI_API_KEY' || apiKey.includes('sua_chave')) {
      this.logger.error('GEMINI_API_KEY não configurada no arquivo .env do backend.');
      return {
        reply: 'A chave da API Gemini não está configurada corretamente no servidor backend. Adicione uma GEMINI_API_KEY válida do Google AI Studio no arquivo .env ou no painel do Render.',
        timestamp: new Date().toISOString(),
      };
    }

    // Fluxo normal de mensagem de texto / chat Gemini
    const modelsToTry = [
      'gemini-1.5-flash',
      'gemini-1.5-pro',
      'gemini-pro',
    ];

    let lastError: any = null;

    // 1. Tentar via chamadas REST diretas (suporte a Bearer tokens AQ. e API Keys AIzaSy)
    for (const modelName of modelsToTry) {
      const startTime = Date.now();
      try {
        const restReply = await this.callGeminiRestApi(modelName, message, apiKey);
        if (restReply) {
          const duration = Date.now() - startTime;
          this.logger.log(`Sucesso via REST (${modelName}) em ${duration}ms`);
          return {
            reply: restReply.trim(),
            type: 'text',
            timestamp: new Date().toISOString(),
          };
        }
      } catch (error: any) {
        lastError = error;
        this.logger.warn(`REST Gemini falhou com modelo ${modelName}: ${error.message || error}`);
      }
    }

    // 2. Fallback via SDK oficial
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
        this.logger.error(`SDK Gemini falhou com modelo ${modelName}:`, { message: error.message, status: error.status });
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

  private async callGeminiRestApi(model: string, prompt: string, apiKey: string): Promise<string | null> {
    const isBearer = apiKey.startsWith('AQ.') || apiKey.startsWith('ya29.') || apiKey.startsWith('ey') || apiKey.length > 50;
    const url = isBearer
      ? `https://generativelanguage.googleapis.com/v1beta/models/${model}:generateContent`
      : `https://generativelanguage.googleapis.com/v1beta/models/${model}:generateContent?key=${apiKey}`;

    const headers: any = {
      'Content-Type': 'application/json',
    };
    if (isBearer) {
      headers['Authorization'] = `Bearer ${apiKey}`;
    }

    const response = await fetch(url, {
      method: 'POST',
      headers: headers,
      body: JSON.stringify({
        contents: [
          {
            parts: [{ text: prompt }],
          },
        ],
      }),
      signal: AbortSignal.timeout(20000),
    });

    if (!response.ok) {
      const errText = await response.text();
      throw new Error(`HTTP ${response.status}: ${errText}`);
    }

    const data = await response.json();
    if (data && data.candidates && data.candidates[0]?.content?.parts?.[0]?.text) {
      return data.candidates[0].content.parts[0].text;
    }
    return null;
  }

  private formatErrorMessage(error: any): string {
    if (!error) {
      return 'Não foi possível obter resposta da IA Otho neste momento. Tente novamente em instantes.';
    }

    const status = error.status || error.code || '';
    const msg = error.message || String(error);

    this.logger.error('Erro detalhado Gemini API:', { status, msg, error });

    if (status === 401 || status === 403 || msg.includes('API_KEY_INVALID') || msg.includes('API key not valid') || msg.includes('unauthorized')) {
      return 'A chave GEMINI_API_KEY no servidor backend é inválida ou expirou. Atualize a chave no painel do Render com uma chave do Google AI Studio.';
    }

    if (status === 429 || msg.includes('RESOURCE_EXHAUSTED') || msg.includes('quota')) {
      return 'O limite de requisições por minuto da API Gemini foi atingido. Aguarde alguns segundos e tente novamente.';
    }

    return `Falha ao se comunicar com a IA Gemini (${status || 'Erro'}): ${msg.substring(0, 150)}. Verifique a chave GEMINI_API_KEY no servidor.`;
  }
}
