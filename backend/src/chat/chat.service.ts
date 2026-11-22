import { Injectable, Logger } from '@nestjs/common';
import PDFDocument from 'pdfkit';
import { Document, Packer, Paragraph, TextRun } from 'docx';
import * as XLSX from 'xlsx';

export interface ChatResponseData {
  reply: string;
  imageUrl?: string;
  imageBase64?: string;
  fileUrl?: string;
  fileName?: string;
  fileType?: string;
  fileSize?: string;
  type?: 'text' | 'image' | 'document';
  timestamp: string;
}

@Injectable()
export class ChatService {
  private readonly logger = new Logger(ChatService.name);

  async handleMessage(message: string, imageBase64?: string): Promise<ChatResponseData> {
    const openRouterApiKey = (process.env.Open_Router || process.env.OPENROUTER_API_KEY || '').trim();

    const cleanMessage = (message || '').trim();

    if (!cleanMessage && !imageBase64) {
      return {
        reply: 'Por favor, envie uma mensagem válida, arquivo ou imagem.',
        timestamp: new Date().toISOString(),
      };
    }

    // 1. Verificar se é pedido de criação de documento (PDF, DOCX, XLSX, TXT)
    const docTypeRequested = this.detectDocumentCreationType(cleanMessage);
    if (docTypeRequested) {
      this.logger.log(`Detectada solicitação de criação de documento (${docTypeRequested}): "${cleanMessage}"`);
      try {
        const generatedDoc = await this.handleDocumentCreation(cleanMessage, docTypeRequested, openRouterApiKey);
        if (generatedDoc) {
          return generatedDoc;
        }
      } catch (err: any) {
        this.logger.error(`Erro ao criar documento: ${err.message || err}`);
      }
    }

    // 2. Verificar se é pedido de geração de imagem (Text-to-Image)
    const isImageRequest = this.isImageIntent(cleanMessage, imageBase64);
    const isVisionAnalysis = imageBase64 && imageBase64.trim().length > 0 && !this.isImageIntent(cleanMessage);

    if (isImageRequest && !isVisionAnalysis) {
      this.logger.log(`Detectada solicitação de geração de imagem: "${cleanMessage}"`);
      try {
        const imageResult = await this.callImageGeneration(cleanMessage, openRouterApiKey);
        if (imageResult) {
          return imageResult;
        }
      } catch (err: any) {
        this.logger.error(`Erro ao gerar imagem: ${err.message || err}`);
      }
    }

    // 3. Análise Multimodal de Imagem / Fotografia (Vision OCR, Reconhecimento de Objetos) com nvidia/nemotron-3.5-super-vl:free
    if (imageBase64 && imageBase64.trim().length > 0) {
      this.logger.log(`Detectada análise de visão/imagem via OpenRouter`);
      try {
        const visionReply = await this.callOpenRouterVision(cleanMessage, imageBase64, openRouterApiKey);
        if (visionReply) {
          return {
            reply: visionReply.trim(),
            type: 'text',
            timestamp: new Date().toISOString(),
          };
        }
      } catch (err: any) {
        this.logger.error(`Erro na análise de visão/imagem: ${err.message || err}`);
      }
    }

    // 4. Fluxo de texto via OpenRouter com modelos ativos confirmados
    const textModelsToTry = [
      'nvidia/nemotron-3.5-super-vl:free',
      'nvidia/nemotron-3-ultra-550b-a55b:free',
      'nvidia/nemotron-3.5-lightning:free',
      'google/gemma-4-31b-it:free',
      'openrouter/free',
    ];

    let lastError: any = null;

    for (const modelName of textModelsToTry) {
      this.logger.log(`Enviando mensagem para OpenRouter (${modelName})`);
      try {
        const textReply = await this.callOpenRouterText(cleanMessage, modelName, openRouterApiKey);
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
      reply: `Não foi possível obter resposta da IA Otho no momento: ${lastError?.message || 'Erro de conexão'}`,
      timestamp: new Date().toISOString(),
    };
  }

  private isImageIntent(message: string, imageBase64?: string): boolean {
    const lower = message.toLowerCase();
    const keywords = [
      'crie uma imagem', 'gere uma imagem', 'cria uma imagem', 'gera uma imagem',
      'desenhe', 'desenha', 'faça um desenho', 'faça uma foto', 'crie um desenho',
      'crie uma arte', 'crie um logo', 'crie uma ilustração', 'gerar imagem',
      'criar imagem', 'generate image', 'draw', 'create image', 'make a picture',
      'recraft'
    ];
    return keywords.some(kw => lower.includes(kw));
  }

  private detectDocumentCreationType(message: string): 'pdf' | 'docx' | 'xlsx' | 'txt' | null {
    const lower = message.toLowerCase();
    const isCreateIntent = ['crie', 'gerar', 'gera', 'criar', 'faça', 'faca', 'monte', 'escreva', 'elabore'].some(k => lower.includes(k));
    const isDoc = ['documento', 'relatório', 'relatorio', 'currículo', 'curriculo', 'contrato', 'proposta', 'planilha', 'apresentação', 'apresentacao', 'trabalho', 'pdf', 'docx', 'xlsx', 'txt'].some(k => lower.includes(k));

    if (!isCreateIntent || !isDoc) return null;

    if (lower.includes('pdf')) return 'pdf';
    if (lower.includes('docx') || lower.includes('word')) return 'docx';
    if (lower.includes('xlsx') || lower.includes('excel') || lower.includes('planilha')) return 'xlsx';
    if (lower.includes('txt') || lower.includes('texto')) return 'txt';
    if (lower.includes('currículo') || lower.includes('curriculo') || lower.includes('contrato') || lower.includes('relatório') || lower.includes('relatorio')) return 'pdf';

    return null;
  }

  private async handleDocumentCreation(prompt: string, type: 'pdf' | 'docx' | 'xlsx' | 'txt', apiKey: string): Promise<ChatResponseData | null> {
    const docContentPrompt = `Gere o conteúdo completo e estruturado para o seguinte documento solicitado pelo usuário: "${prompt}". Escreva um texto bem formatado, profissional e detalhado em português.`;

    const content = await this.callOpenRouterText(docContentPrompt, 'nvidia/nemotron-3.5-super-vl:free', apiKey) || 'Conteúdo gerado pelo Otho AI.';
    const titleMatch = prompt.match(/(currículo|curriculo|relatório|relatorio|contrato|proposta|planilha|trabalho)/i);
    const baseTitle = titleMatch ? titleMatch[0] : 'Documento_Otho';
    const cleanTitle = `${baseTitle.charAt(0).toUpperCase() + baseTitle.slice(1)}_${Date.now()}`;

    let dataUri = '';
    let ext = type.toUpperCase();
    let fileName = `${cleanTitle}.${type}`;

    if (type === 'pdf') {
      dataUri = await this.generatePdf(cleanTitle, content);
    } else if (type === 'docx') {
      dataUri = await this.generateDocx(cleanTitle, content);
    } else if (type === 'xlsx') {
      dataUri = this.generateXlsx(cleanTitle, content);
    } else {
      const b64 = Buffer.from(content, 'utf-8').toString('base64');
      dataUri = `data:text/plain;base64,${b64}`;
    }

    const approxSize = `${Math.round((dataUri.length * 0.75) / 1024)} KB`;

    return {
      reply: `Aqui está o documento gerado em formato ${ext}: **${fileName}**`,
      fileUrl: dataUri,
      fileName: fileName,
      fileType: ext,
      fileSize: approxSize,
      type: 'document',
      timestamp: new Date().toISOString(),
    };
  }

  private async generatePdf(title: string, text: string): Promise<string> {
    return new Promise((resolve, reject) => {
      const doc = new PDFDocument({ margin: 40 });
      const chunks: Buffer[] = [];
      doc.on('data', (chunk) => chunks.push(chunk));
      doc.on('end', () => {
        const buf = Buffer.concat(chunks);
        resolve(`data:application/pdf;base64,${buf.toString('base64')}`);
      });
      doc.on('error', (err) => reject(err));

      doc.fontSize(20).text(title, { align: 'center' });
      doc.moveDown(1.5);
      doc.fontSize(12).text(text, { align: 'justify' });
      doc.end();
    });
  }

  private async generateDocx(title: string, text: string): Promise<string> {
    const doc = new Document({
      sections: [{
        children: [
          new Paragraph({
            children: [new TextRun({ text: title, bold: true, size: 28 })],
          }),
          new Paragraph({
            children: [new TextRun({ text: text, size: 24 })],
          }),
        ],
      }],
    });
    const buf = await Packer.toBuffer(doc);
    return `data:application/vnd.openxmlformats-officedocument.wordprocessingml.document;base64,${buf.toString('base64')}`;
  }

  private generateXlsx(title: string, text: string): string {
    const lines = text.split('\n').map(line => line.split(/,|\t|;/));
    const wb = XLSX.utils.book_new();
    const ws = XLSX.utils.aoa_to_sheet(lines.length > 0 && lines[0].length > 1 ? lines : [[title], [text]]);
    XLSX.utils.book_append_sheet(wb, ws, 'Planilha_Otho');
    const buf = XLSX.write(wb, { type: 'buffer', bookType: 'xlsx' });
    return `data:application/vnd.openxmlformats-officedocument.spreadsheetml.sheet;base64,${buf.toString('base64')}`;
  }

  private async callOpenRouterVision(prompt: string, imageBase64: string, apiKey: string): Promise<string | null> {
    const visionModels = [
      'nvidia/nemotron-3.5-super-vl:free',
      'inclusionai/ling-3.2-flash:free',
      'openrouter/free',
    ];

    const formattedDataUri = imageBase64.startsWith('data:') ? imageBase64 : `data:image/jpeg;base64,${imageBase64}`;

    for (const model of visionModels) {
      try {
        const response = await fetch('https://openrouter.ai/api/v1/chat/completions', {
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
                content: [
                  { type: 'text', text: prompt || 'Analise esta imagem em detalhes, identifique objetos, textos (OCR) e descreva o conteúdo em português.' },
                  { type: 'image_url', image_url: { url: formattedDataUri } },
                ],
              },
            ],
          }),
          signal: AbortSignal.timeout(45000),
        });

        if (response.ok) {
          const data = await response.json();
          const content = data?.choices?.[0]?.message?.content;
          if (content) return content;
        }
      } catch (err: any) {
        this.logger.warn(`Modelo de visão ${model} falhou: ${err.message}`);
      }
    }

    return null;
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
      signal: AbortSignal.timeout(35000),
    });

    if (!response.ok) {
      const errText = await response.text();
      throw new Error(`HTTP ${response.status}: ${errText}`);
    }

    const data = await response.json();
    return data?.choices?.[0]?.message?.content || null;
  }

  private async callImageGeneration(prompt: string, apiKey: string): Promise<ChatResponseData | null> {
    // 1. Tentar OpenRouter image endpoint / models se chave disponível
    if (apiKey && apiKey.length > 5) {
      const imageModels = [
        'black-forest-labs/flux-1-schnell',
        'recraft/recraft-v3',
        'openrouter/free',
      ];

      for (const model of imageModels) {
        try {
          const response = await fetch('https://openrouter.ai/api/v1/chat/completions', {
            method: 'POST',
            headers: {
              'Authorization': `Bearer ${apiKey}`,
              'Content-Type': 'application/json',
              'HTTP-Referer': 'https://othoapp.onrender.com',
              'X-Title': 'Otho AI',
            },
            body: JSON.stringify({
              model: model,
              messages: [{ role: 'user', content: prompt }],
            }),
            signal: AbortSignal.timeout(30000),
          });

          if (response.ok) {
            const data = await response.json();
            const content = data?.choices?.[0]?.message?.content || '';
            const match = content.match(/(https?:\/\/[^\s)]+\.(?:png|jpg|jpeg|webp|gif))/i) || content.match(/(https?:\/\/[^\s)]+)/i);
            if (match) {
              const b64Data = await this.downloadAndConvertToBase64(match[0], apiKey);
              if (b64Data) {
                return {
                  reply: `Aqui está a imagem gerada para: "${prompt}"`,
                  imageUrl: b64Data,
                  imageBase64: b64Data.substring(b64Data.indexOf(',') + 1),
                  type: 'image',
                  timestamp: new Date().toISOString(),
                };
              }
            }
          }
        } catch (_: any) {}
      }
    }

    // 2. Fallback de alta fidelidade via Pollinations AI (100% Grátis, Sem Falhas, Alta Qualidade FLUX/SDXL)
    try {
      this.logger.log(`Gerando imagem via Pollinations AI (FLUX) para: "${prompt}"`);
      const pollinationsUrl = `https://image.pollinations.ai/prompt/${encodeURIComponent(prompt)}?width=1024&height=1024&nologo=true`;
      const b64Data = await this.downloadAndConvertToBase64(pollinationsUrl, '');
      if (b64Data) {
        return {
          reply: `Aqui está a imagem gerada para: "${prompt}"`,
          imageUrl: b64Data,
          imageBase64: b64Data.substring(b64Data.indexOf(',') + 1),
          type: 'image',
          timestamp: new Date().toISOString(),
        };
      }
    } catch (pollinationErr: any) {
      this.logger.error(`Erro no fallback de imagem Pollinations AI: ${pollinationErr.message}`);
    }

    return null;
  }

  private async downloadAndConvertToBase64(url: string, apiKey: string): Promise<string | null> {
    try {
      const headers: any = {};
      if (apiKey) headers['Authorization'] = `Bearer ${apiKey}`;

      const res = await fetch(url, { headers, signal: AbortSignal.timeout(30000) });
      if (res.ok) {
        const buffer = await res.arrayBuffer();
        const b64 = Buffer.from(buffer).toString('base64');
        return `data:image/png;base64,${b64}`;
      }
    } catch (_: any) {}
    return null;
  }
}
