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
      this.logger.log(`Detectada solicitação de geração de imagem via Cloudflare Workers AI: "${message}"`);
      const imageResult = await this.handleCloudflareImageGeneration(message || '');
      if (imageResult) {
        return imageResult;
      }

      return {
        reply: 'Não foi possível gerar a imagem via Cloudflare Workers AI. Verifique se as variáveis ACCOUNT_ID_CLOUDFLARE e API_TOKEN_CLOUDFLARE estão configuradas corretamente no arquivo .env do backend.',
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
      'gemini-2.0-flash',
      'gemini-1.5-flash',
      'gemini-1.5-pro',
      'gemini-2.0-flash-lite',
    ];

    let lastError: any = null;
    const genAI = new GoogleGenerativeAI(apiKey);

    // 1. Tentar via SDK oficial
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
            type: 'text',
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

  private async handleCloudflareImageGeneration(prompt: string): Promise<ChatResponseData | null> {
    const accountId = (process.env.ACCOUNT_ID_CLOUDFLARE || process.env.CLOUDFLARE_ACCOUNT_ID || '').trim();
    const apiToken = (process.env.API_TOKEN_CLOUDFLARE || process.env.CLOUDFLARE_API_TOKEN || '').trim();

    const isPlaceholder = (val: string) => !val || val.includes('insira') || val.includes('seu_') || val.includes('YOUR_') || val.length < 5;

    if (isPlaceholder(accountId) || isPlaceholder(apiToken)) {
      this.logger.error('ACCOUNT_ID_CLOUDFLARE ou API_TOKEN_CLOUDFLARE não estão configurados com valores reais.');
      return {
        reply: 'Não foi possível gerar a imagem: As variáveis ACCOUNT_ID_CLOUDFLARE ou API_TOKEN_CLOUDFLARE ainda contêm valores de exemplo. Adicione as chaves reais da Cloudflare no arquivo .env ou no painel do Render.',
        timestamp: new Date().toISOString(),
      };
    }

    const cleanPrompt = prompt.trim() || 'High quality realistic detailed photograph';

    // Lista de modelos de geração de imagem do Cloudflare Workers AI
    const cloudflareModels = [
      '@cf/black-forest-labs/flux-1-schnell',
      '@cf/stabilityai/stable-diffusion-xl-base-1.0',
      '@cf/bytedance/stable-diffusion-xl-lightning',
      '@cf/runwayml/stable-diffusion-v1-5',
    ];

    let lastErrorDetail = '';

    for (const modelName of cloudflareModels) {
      try {
        const startTime = Date.now();
        this.logger.log(`Iniciando geração de imagem no Cloudflare Workers AI com modelo: ${modelName}`);
        const result = await this.callCloudflareWorkersAiApi(accountId, apiToken, modelName, cleanPrompt);
        if (result) {
          const duration = Date.now() - startTime;
          this.logger.log(`Imagem gerada com sucesso via Cloudflare Workers AI (${modelName}) em ${duration}ms`);
          const fullDataUri = `data:${result.mimeType};base64,${result.imageBase64}`;
          return {
            reply: cleanPrompt ? `Aqui está a imagem gerada para: "${cleanPrompt}"` : 'Aqui está a imagem gerada pelo Otho com Cloudflare Workers AI:',
            imageUrl: fullDataUri,
            imageBase64: result.imageBase64,
            type: 'image',
            timestamp: new Date().toISOString(),
          };
        }
      } catch (err: any) {
        lastErrorDetail = err.message || String(err);
        this.logger.warn(`Cloudflare Workers AI modelo ${modelName} falhou: ${lastErrorDetail}`);
      }
    }

    return {
      reply: `Falha na geração de imagem via Cloudflare Workers AI (${lastErrorDetail || 'Erro desconhecido'}). Verifique se o API Token possui a permissão 'Workers AI (Read/Execute)' e se o Account ID está correto no painel da Cloudflare.`,
      timestamp: new Date().toISOString(),
    };
  }

  private async callCloudflareWorkersAiApi(
    accountId: string,
    apiToken: string,
    modelName: string,
    prompt: string,
  ): Promise<{ imageBase64: string; mimeType: string } | null> {
    const url = `https://api.cloudflare.com/client/v4/accounts/${accountId}/ai/run/${modelName}`;

    // Payload limpo e otimizado dependendo do modelo
    const bodyPayload: any = { prompt: prompt };
    if (modelName.includes('flux') || modelName.includes('lightning')) {
      bodyPayload.num_steps = 4;
    } else if (modelName.includes('stable-diffusion')) {
      bodyPayload.num_steps = 20;
    }

    const response = await fetch(url, {
      method: 'POST',
      headers: {
        'Authorization': `Bearer ${apiToken}`,
        'Content-Type': 'application/json',
      },
      body: JSON.stringify(bodyPayload),
      signal: AbortSignal.timeout(60000),
    });

    if (!response.ok) {
      const errText = await response.text();
      throw new Error(`HTTP ${response.status} de ${modelName}: ${errText.substring(0, 200)}`);
    }

    const contentType = response.headers.get('content-type') || '';

    if (contentType.includes('application/json')) {
      const json = await response.json();
      if (json?.result?.image) {
        return {
          imageBase64: json.result.image,
          mimeType: 'image/png',
        };
      }
    } else {
      const arrayBuffer = await response.arrayBuffer();
      const buffer = Buffer.from(arrayBuffer);
      if (buffer.length > 0) {
        const mimeType = contentType.startsWith('image/') ? contentType : 'image/png';
        return {
          imageBase64: buffer.toString('base64'),
          mimeType: mimeType,
        };
      }
    }

    return null;
  }

  private cleanBase64String(rawBase64: string): string {
    if (rawBase64.includes(',')) {
      return rawBase64.split(',')[1];
    }
    return rawBase64.trim();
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
      signal: AbortSignal.timeout(15000),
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

