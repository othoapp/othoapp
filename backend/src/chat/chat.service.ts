import { Injectable, Logger } from '@nestjs/common';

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
    const openRouterApiKey = (process.env.Open_Router || process.env.OPENROUTER_API_KEY || '').trim();

    if (!openRouterApiKey || openRouterApiKey === '' || openRouterApiKey.includes('sua_chave')) {
      this.logger.error('Open_Router API key não configurada no backend.');
      return {
        reply: 'A chave da API OpenRouter (Open_Router) não está configurada no servidor backend. Adicione a chave nas Environment Variables do Render.',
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
      this.logger.log(`Detectada solicitação de imagem via OpenRouter (recraft/recraft-v4.1-flash-v2:free): "${message}"`);
      try {
        const imageResult = await this.callOpenRouterImage(message || '', openRouterApiKey);
        if (imageResult) {
          return imageResult;
        }
      } catch (err: any) {
        this.logger.error(`Erro ao gerar imagem via OpenRouter: ${err.message || err}`);
      }
      return {
        reply: 'Não foi possível gerar a imagem através do modelo Recraft no OpenRouter neste momento.',
        timestamp: new Date().toISOString(),
      };
    }

    // Fluxo de texto via OpenRouter com múltiplos modelos de fallback para garantir 100% de estabilidade
    const textModelsToTry = [
      'nvidia/nemotron-3-ultra-550b-a55b:free',
      'google/gemini-2.0-flash-exp:free',
      'meta-llama/llama-3.3-70b-instruct:free',
    ];

    let lastError: any = null;

    for (const modelName of textModelsToTry) {
      this.logger.log(`Enviando mensagem de texto para OpenRouter (${modelName})`);
      try {
        const textReply = await this.callOpenRouterText(message, modelName, openRouterApiKey);
        if (textReply) {
          return {
            reply: textReply.trim(),
            type: 'text',
            timestamp: new Date().toISOString(),
          };
        }
      } catch (error: any) {
        lastError = error;
        this.logger.warn(`OpenRouter modelo ${modelName} falhou: ${error.message || error}`);
      }
    }

    return {
      reply: `Falha ao se comunicar com a IA via OpenRouter: ${lastError?.message || 'Erro desconhecido'}`,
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

  private async callOpenRouterText(prompt: string, model: string, apiKey: string): Promise<string | null> {
    const url = 'https://openrouter.ai/api/v1/chat/completions';

    const response = await fetch(url, {
      method: 'POST',
      headers: {
        'Authorization': `Bearer ${apiKey}`,
        'Content-Type': 'application/json',
        'HTTP-Referer': 'https://othoapp.onrender.com',
        'X-Title': 'Otho AI',
      },
      body: JSON.stringify({
        model: model,
        messages: [
          {
            role: 'user',
            content: prompt,
          },
        ],
      }),
      signal: AbortSignal.timeout(30000),
    });

    if (!response.ok) {
      const errText = await response.text();
      throw new Error(`HTTP ${response.status}: ${errText}`);
    }

    const data = await response.json();
    return data?.choices?.[0]?.message?.content || null;
  }

  private async callOpenRouterImage(prompt: string, apiKey: string): Promise<ChatResponseData | null> {
    let rawImageUrl: string | null = null;

    // 1. Tentar endpoint /api/v1/images/generations
    try {
      const imgRes = await fetch('https://openrouter.ai/api/v1/images/generations', {
        method: 'POST',
        headers: {
          'Authorization': `Bearer ${apiKey}`,
          'Content-Type': 'application/json',
          'HTTP-Referer': 'https://othoapp.onrender.com',
          'X-Title': 'Otho AI',
        },
        body: JSON.stringify({
          model: 'recraft/recraft-v4.1-flash-v2:free',
          prompt: prompt,
          n: 1,
        }),
        signal: AbortSignal.timeout(45000),
      });

      if (imgRes.ok) {
        const imgData = await imgRes.json();
        rawImageUrl = imgData?.data?.[0]?.url || imgData?.data?.[0]?.b64_json || null;
      }
    } catch (e: any) {
      this.logger.warn(`OpenRouter /images/generations falhou: ${e.message}, tentando chat/completions`);
    }

    // 2. Fallback via /api/v1/chat/completions se necessário
    if (!rawImageUrl) {
      const url = 'https://openrouter.ai/api/v1/chat/completions';
      const response = await fetch(url, {
        method: 'POST',
        headers: {
          'Authorization': `Bearer ${apiKey}`,
          'Content-Type': 'application/json',
          'HTTP-Referer': 'https://othoapp.onrender.com',
          'X-Title': 'Otho AI',
        },
        body: JSON.stringify({
          model: 'recraft/recraft-v4.1-flash-v2:free',
          messages: [
            {
              role: 'user',
              content: prompt,
            },
          ],
        }),
        signal: AbortSignal.timeout(45000),
      });

      if (!response.ok) {
        const errText = await response.text();
        throw new Error(`HTTP ${response.status}: ${errText}`);
      }

      const data = await response.json();
      const content = data?.choices?.[0]?.message?.content || '';

      const markdownMatch = content.match(/\!\[.*?\]\((https?:\/\/[^\s)]+)\)/);
      const directUrlMatch = content.match(/(https?:\/\/[^\s)]+\.(?:png|jpg|jpeg|webp|gif|svg))/i);
      const anyHttpMatch = content.match(/(https?:\/\/[^\s)]+)/i);

      rawImageUrl = markdownMatch?.[1] || directUrlMatch?.[1] || (anyHttpMatch?.[1] ? anyHttpMatch[1] : null);
    }

    if (rawImageUrl) {
      let finalImageUrl = rawImageUrl;
      let finalBase64: string | null = null;

      if (rawImageUrl.startsWith('http')) {
        try {
          const downloadRes = await fetch(rawImageUrl, {
            headers: { 'Authorization': `Bearer ${apiKey}` },
            signal: AbortSignal.timeout(30000),
          });
          if (downloadRes.ok) {
            const buffer = await downloadRes.arrayBuffer();
            const b64 = Buffer.from(buffer).toString('base64');
            finalBase64 = b64;
            finalImageUrl = `data:image/png;base64,${b64}`;
          }
        } catch (downloadErr: any) {
          this.logger.warn(`Falha ao converter imagem para base64: ${downloadErr.message}`);
        }
      } else if (!rawImageUrl.startsWith('data:')) {
        finalBase64 = rawImageUrl;
        finalImageUrl = `data:image/png;base64,${rawImageUrl}`;
      } else {
        finalBase64 = rawImageUrl.substring(rawImageUrl.indexOf(',') + 1);
        finalImageUrl = rawImageUrl;
      }

      return {
        reply: `Aqui está a imagem gerada para: "${prompt}"`,
        imageUrl: finalImageUrl,
        imageBase64: finalBase64,
        type: 'image',
        timestamp: new Date().toISOString(),
      };
    }

    return null;
  }
}
