import { Injectable, Logger } from '@nestjs/common';
import { GoogleGenAI } from '@google/genai';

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
    const apiKey = (process.env.GEMINI_API_KEY || '').trim();

    if (!apiKey || apiKey === '' || apiKey === 'YOUR_GEMINI_API_KEY') {
      this.logger.error('GEMINI_API_KEY não configurada no arquivo .env do backend.');
      return {
        reply: 'A chave da API Gemini não está configurada no servidor backend. Adicione GEMINI_API_KEY no arquivo .env ou no painel do Render.',
        timestamp: new Date().toISOString(),
      };
    }

    if ((!message || message.trim() === '') && !imageBase64) {
      return {
        reply: 'Por favor, envie uma mensagem válida.',
        timestamp: new Date().toISOString(),
      };
    }

    // Verificar se o pedido é para gerar imagem
    const isImageRequest = this.isImageIntent(message || '', imageBase64);

    if (isImageRequest) {
      this.logger.log(`Detectada solicitação de imagem. A integração com Cloudflare foi removida.`);
      return {
        reply: 'A geração de imagens via Cloudflare foi removida. Em breve um novo provedor de imagens será integrado!',
        timestamp: new Date().toISOString(),
      };
    }

    // Modelos a tentar com @google/genai
    const modelsToTry = [
      'gemini-2.0-flash',
      'gemini-1.5-flash',
      'gemini-2.0-flash-lite',
      'gemini-1.5-flash-latest',
    ];

    let lastError: any = null;

    // 1. Tentar via novo SDK @google/genai
    try {
      const ai = new GoogleGenAI({ apiKey });
      for (const modelName of modelsToTry) {
        const startTime = Date.now();
        try {
          const response = await ai.models.generateContent({
            model: modelName,
            contents: message,
          });

          const replyText = response.text;
          if (replyText) {
            const duration = Date.now() - startTime;
            this.logger.log(`Sucesso via SDK @google/genai (${modelName}) em ${duration}ms`);
            return {
              reply: replyText.trim(),
              type: 'text',
              timestamp: new Date().toISOString(),
            };
          }
        } catch (error: any) {
          lastError = error;
          this.logger.warn(`SDK @google/genai falhou com modelo ${modelName} - Status: ${error.status || 'unknown'}, Mensagem: ${error.message || error}`);
        }
      }
    } catch (sdkInitError: any) {
      lastError = sdkInitError;
      this.logger.error(`Erro ao inicializar SDK @google/genai: ${sdkInitError.message || sdkInitError}`);
    }

    // 2. Fallback via chamadas REST enviando x-goog-api-key no header (sem colocar na URL)
    for (const modelName of modelsToTry) {
      const startTime = Date.now();
      try {
        const restReply = await this.callGeminiRestApi(modelName, message, apiKey);
        if (restReply) {
          const duration = Date.now() - startTime;
          this.logger.log(`Sucesso via REST com x-goog-api-key (${modelName}) em ${duration}ms`);
          return {
            reply: restReply.trim(),
            type: 'text',
            timestamp: new Date().toISOString(),
          };
        }
      } catch (error: any) {
        lastError = error;
        this.logger.warn(`REST Gemini falhou com modelo ${modelName} - Status: ${error.status || 'unknown'}, Mensagem: ${error.message || error}`);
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
    const url = `https://generativelanguage.googleapis.com/v1beta/models/${model}:generateContent`;

    const response = await fetch(url, {
      method: 'POST',
      headers: {
        'Content-Type': 'application/json',
        'x-goog-api-key': apiKey,
      },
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
      this.logger.error(`API Gemini REST Erro - Status: ${response.status}, Resposta: ${errText.substring(0, 200)}`);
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

    const status = error.status || error.code || 'unknown';
    const msg = error.message || String(error);

    this.logger.error(`Erro detalhado Gemini API - Status: ${status}, Mensagem: ${msg}`);

    if (status === 401 || status === 403 || msg.includes('API_KEY_INVALID') || msg.includes('API key not valid') || msg.includes('unauthorized')) {
      return 'A chave GEMINI_API_KEY no servidor backend é inválida ou expirou. Atualize a chave no painel do Render.';
    }

    if (status === 429 || msg.includes('RESOURCE_EXHAUSTED') || msg.includes('quota')) {
      return 'O limite de requisições por minuto da API Gemini foi atingido. Aguarde alguns segundos e tente novamente.';
    }

    return `Falha ao se comunicar com a IA Gemini (Status ${status}): ${msg.substring(0, 120)}. Verifique a chave GEMINI_API_KEY no servidor.`;
  }
}
