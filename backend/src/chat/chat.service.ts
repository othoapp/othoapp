import { Injectable, Logger } from '@nestjs/common';
import { GoogleGenerativeAI } from '@google/generative-ai';

@Injectable()
export class ChatService {
  private readonly logger = new Logger(ChatService.name);

  async handleMessage(message: string): Promise<{ reply: string; timestamp: string }> {
    const apiKey = process.env.GEMINI_API_KEY || process.env.API_KEY;

    if (!apiKey || apiKey.trim() === '' || apiKey === 'YOUR_GEMINI_API_KEY') {
      this.logger.error('GEMINI_API_KEY não configurada no arquivo .env do backend.');
      return {
        reply: 'A chave da API Gemini não está configurada no servidor backend. Adicione GEMINI_API_KEY no arquivo .env do backend.',
        timestamp: new Date().toISOString(),
      };
    }

    if (!message || message.trim() === '') {
      return {
        reply: 'Por favor, envie uma mensagem válida.',
        timestamp: new Date().toISOString(),
      };
    }

    // Modelos ultra-rápidos recomendados (Flash-Lite geram respostas em < 1 segundo)
    const modelsToTry = [
      'gemini-3.5-flash-lite',
      'gemini-3.1-flash-lite',
      'gemini-flash-latest',
      'gemini-3.5-flash',
      'gemini-3.7-flash',
    ];

    let lastError: any = null;
    const genAI = new GoogleGenerativeAI(apiKey);

    // 1. Tentar via SDK oficial (ultra-rápido)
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
            timestamp: new Date().toISOString(),
          };
        }
      } catch (error: any) {
        lastError = error;
        this.logger.warn(`SDK Gemini falhou com modelo ${modelName}: ${error.message || error}`);
      }
    }

    // 2. Fallback via chamadas REST diretas
    for (const modelName of modelsToTry) {
      const startTime = Date.now();
      try {
        const restReply = await this.callGeminiRestApi(modelName, message, apiKey);
        if (restReply) {
          const duration = Date.now() - startTime;
          this.logger.log(`Sucesso via REST (${modelName}) em ${duration}ms`);
          return {
            reply: restReply.trim(),
            timestamp: new Date().toISOString(),
          };
        }
      } catch (error: any) {
        lastError = error;
        this.logger.warn(`REST Gemini falhou com modelo ${modelName}: ${error.message || error}`);
      }
    }

    return {
      reply: this.formatErrorMessage(lastError),
      timestamp: new Date().toISOString(),
    };
  }

  private async callGeminiRestApi(model: string, prompt: string, apiKey: string): Promise<string | null> {
    const url = `https://generativelanguage.googleapis.com/v1beta/models/${model}:generateContent?key=${apiKey}`;
    const response = await fetch(url, {
      method: 'POST',
      headers: {
        'Content-Type': 'application/json',
      },
      body: JSON.stringify({
        contents: [
          {
            parts: [{ text: prompt }],
          },
        ],
      }),
      signal: AbortSignal.timeout(10000), // Timeout de 10s por tentativa REST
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
