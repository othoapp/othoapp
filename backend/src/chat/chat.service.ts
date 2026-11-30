import { Injectable, Logger } from '@nestjs/common';
import PDFDocument from 'pdfkit';
import { Document, Packer, Paragraph, TextRun } from 'docx';
import * as XLSX from 'xlsx';
import { SupabaseService } from '../supabase/supabase.service';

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

  constructor(private readonly supabaseService: SupabaseService) {}

  async handleMessage(message: string, imageBase64?: string, chatId?: string, userEmail?: string, aiId?: string): Promise<ChatResponseData> {
    const openRouterApiKey = (process.env.Open_Router || process.env.OPENROUTER_API_KEY || '').trim();

    if (!openRouterApiKey || openRouterApiKey === '' || openRouterApiKey.includes('sua_chave')) {
      this.logger.error('Open_Router API key não configurada no backend.');
      return {
        reply: 'A chave da API OpenRouter (Open_Router) não está configurada no servidor backend. Adicione a chave nas Environment Variables do Render.',
        timestamp: new Date().toISOString(),
      };
    }

    const cleanMessage = (message || '').trim();

    if (!cleanMessage && !imageBase64) {
      return {
        reply: 'Por favor, envie uma mensagem válida, arquivo ou imagem.',
        timestamp: new Date().toISOString(),
      };
    }

    let responseData: ChatResponseData | null = null;

    // 1. Verificar se é pedido de criação de documento (PDF, DOCX, XLSX, TXT)
    const docTypeRequested = this.detectDocumentCreationType(cleanMessage);
    if (docTypeRequested) {
      this.logger.log(`Detectada solicitação de criação de documento (${docTypeRequested}): "${cleanMessage}"`);
      try {
        responseData = await this.handleDocumentCreation(cleanMessage, docTypeRequested, openRouterApiKey);
      } catch (err: any) {
        this.logger.error(`Erro ao criar documento: ${err.message || err}`);
      }
    }

    // 2. Geração de Imagem (recraft/recraft-v4.1-flash-v2:free)
    const isImageRequest = this.isImageIntent(cleanMessage, imageBase64);
    const isVisionAnalysis = imageBase64 && imageBase64.trim().length > 0 && !this.isImageIntent(cleanMessage);

    if (!responseData && isImageRequest && !isVisionAnalysis) {
      this.logger.log(`Gerando imagem via recraft/recraft-v4.1-flash-v2:free: "${cleanMessage}"`);
      try {
        responseData = await this.callOpenRouterImage(cleanMessage, openRouterApiKey);
      } catch (err: any) {
        this.logger.error(`Erro ao gerar imagem via recraft: ${err.message || err}`);
      }
      if (!responseData) {
        responseData = {
          reply: 'Não foi possível gerar a imagem através do modelo recraft no OpenRouter neste momento.',
          timestamp: new Date().toISOString(),
        };
      }
    }

    // 3. Análise Multimodal de Visão/Imagem com nvidia/nemotron-3.5-super-vl:free
    if (!responseData && imageBase64 && imageBase64.trim().length > 0) {
      this.logger.log(`Análise de imagem via nvidia/nemotron-3.5-super-vl:free`);
      try {
        const visionReply = await this.callOpenRouterVision(cleanMessage, imageBase64, openRouterApiKey);
        if (visionReply) {
          responseData = {
            reply: visionReply.trim(),
            type: 'text',
            timestamp: new Date().toISOString(),
          };
        }
      } catch (err: any) {
        this.logger.error(`Erro na análise de visão: ${err.message || err}`);
      }
    }

    // 4. Fluxo de Texto (Nvidia Nemotron)
    if (!responseData) {
      const textModelsToTry = [
        'nvidia/nemotron-3.5-super-vl:free',
        'nvidia/nemotron-3-ultra-550b-a55b:free',
      ];

      let lastError: any = null;

      for (const modelName of textModelsToTry) {
        this.logger.log(`Enviando mensagem de texto para OpenRouter (${modelName})`);
        try {
          const textReply = await this.callOpenRouterText(cleanMessage, modelName, openRouterApiKey);
          if (textReply) {
            responseData = {
              reply: textReply.trim(),
              type: 'text',
              timestamp: new Date().toISOString(),
            };
            break;
          }
        } catch (error: any) {
          lastError = error;
          this.logger.warn(`Modelo ${modelName} falhou: ${error.message || error}`);
        }
      }

      if (!responseData) {
        responseData = {
          reply: `Não foi possível obter resposta da IA Otho: ${lastError?.message || 'Erro de conexão'}`,
          timestamp: new Date().toISOString(),
        };
      }
    }

    // Salvar conversa e mensagens no Supabase
    try {
      const activeChatId = chatId || 'chat_' + Date.now();
      const url = this.supabaseService.getUrl();
      const key = this.supabaseService.getKey();
      const serviceKey = process.env.SUPABASE_SERVICE_ROLE_KEY || key;
      const adminHeaders: Record<string, string> = { 'apikey': key, 'Content-Type': 'application/json', 'Prefer': 'return=representation' };
      if (serviceKey && serviceKey.split('.').length === 3) {
        adminHeaders['Authorization'] = `Bearer ${serviceKey}`;
      }

      // 1. Buscar se o chat já existe para NÃO sobrescrever o título renomeado pelo usuário
      const chatLookupRes = await fetch(`${url}/rest/v1/chats?id=eq.${encodeURIComponent(activeChatId)}&select=*`, {
        headers: adminHeaders,
      });
      const chatLookupRows = await chatLookupRes.json();
      const existingChat = Array.isArray(chatLookupRows) && chatLookupRows.length > 0 ? chatLookupRows[0] : null;

      const chatTitle = (existingChat && existingChat.title && existingChat.title !== 'Nova conversa')
        ? existingChat.title
        : (cleanMessage.substring(0, 28) || 'Nova conversa');

      const chatPayload: any = {
        id: activeChatId,
        title: chatTitle,
        email: userEmail || existingChat?.email || null,
        ai_id: aiId || existingChat?.ai_id || 'otho_main',
      };

      if (existingChat) {
        await fetch(`${url}/rest/v1/chats?id=eq.${encodeURIComponent(activeChatId)}`, {
          method: 'PATCH',
          headers: adminHeaders,
          body: JSON.stringify(chatPayload),
        });
      } else {
        await fetch(`${url}/rest/v1/chats`, {
          method: 'POST',
          headers: adminHeaders,
          body: JSON.stringify(chatPayload),
        });
      }

      // 2. Gravar mensagens
      await fetch(`${url}/rest/v1/messages`, {
        method: 'POST',
        headers: adminHeaders,
        body: JSON.stringify({
          chat_id: activeChatId,
          is_user: true,
          text: cleanMessage,
        }),
      });

      await fetch(`${url}/rest/v1/messages`, {
        method: 'POST',
        headers: adminHeaders,
        body: JSON.stringify({
          chat_id: activeChatId,
          is_user: false,
          text: responseData.reply,
        }),
      });

      this.logger.log(`Conversa ${activeChatId} ("${chatTitle}") e mensagens salvas no Supabase com sucesso.`);
    } catch (sbErr: any) {
      this.logger.error(`Excecao ao salvar no Supabase: ${sbErr.message}`, sbErr.stack);
    }

    return responseData;
  }

  async deleteChat(chatId: string) {
    try {
      const url = this.supabaseService.getUrl();
      const key = this.supabaseService.getKey();
      const serviceKey = process.env.SUPABASE_SERVICE_ROLE_KEY || key;
      const adminHeaders: Record<string, string> = { 'apikey': key };
      if (serviceKey && serviceKey.split('.').length === 3) {
        adminHeaders['Authorization'] = `Bearer ${serviceKey}`;
      }

      await fetch(`${url}/rest/v1/messages?chat_id=eq.${encodeURIComponent(chatId)}`, {
        method: 'DELETE',
        headers: adminHeaders,
      });
      await fetch(`${url}/rest/v1/chats?id=eq.${encodeURIComponent(chatId)}`, {
        method: 'DELETE',
        headers: adminHeaders,
      });
      this.logger.log(`Chat ${chatId} e suas mensagens foram apagados do Supabase com sucesso.`);
      return { success: true };
    } catch (err: any) {
      this.logger.error(`Erro ao deletar chat no Supabase: ${err.message}`);
      return { success: false, message: err.message };
    }
  }

  async updateChat(chatId: string, title?: string, isPinned?: boolean, userEmail?: string) {
    try {
      const url = this.supabaseService.getUrl();
      const key = this.supabaseService.getKey();
      const serviceKey = process.env.SUPABASE_SERVICE_ROLE_KEY || key;
      const adminHeaders: Record<string, string> = {
        'apikey': key,
        'Content-Type': 'application/json',
        'Prefer': 'return=representation',
      };
      if (serviceKey && serviceKey.split('.').length === 3) {
        adminHeaders['Authorization'] = `Bearer ${serviceKey}`;
      }

      const payload: any = {};
      if (title !== undefined) payload.title = title;
      if (isPinned !== undefined) payload.is_pinned = isPinned;
      if (userEmail !== undefined) payload.email = userEmail;

      const patchRes = await fetch(`${url}/rest/v1/chats?id=eq.${encodeURIComponent(chatId)}`, {
        method: 'PATCH',
        headers: adminHeaders,
        body: JSON.stringify(payload),
      });

      const patched = await patchRes.json();
      if (!patchRes.ok || !Array.isArray(patched) || patched.length === 0) {
        payload.id = chatId;
        const postRes = await fetch(`${url}/rest/v1/chats`, {
          method: 'POST',
          headers: adminHeaders,
          body: JSON.stringify(payload),
        });
        if (!postRes.ok) {
          const errText = await postRes.text();
          this.logger.error(`Supabase POST error em chats (${postRes.status}): ${errText}`);
        }
      }

      this.logger.log(`Chat ${chatId} renomeado/atualizado com sucesso no Supabase para: "${title}" (Email: ${userEmail})`);
      return { success: true };
    } catch (err: any) {
      this.logger.error(`Erro ao atualizar chat no Supabase: ${err.message}`);
      return { success: false, message: err.message };
    }
  }

  async getUserChatHistory(userEmail: string) {
    try {
      if (!userEmail) return { success: false, chats: [] };
      const url = this.supabaseService.getUrl();
      const key = this.supabaseService.getKey();
      const serviceKey = process.env.SUPABASE_SERVICE_ROLE_KEY || key;
      const adminHeaders: Record<string, string> = { 'apikey': key };
      if (serviceKey && serviceKey.split('.').length === 3) {
        adminHeaders['Authorization'] = `Bearer ${serviceKey}`;
      }

      const chatsRes = await fetch(`${url}/rest/v1/chats?email=eq.${encodeURIComponent(userEmail)}&select=*`, {
        headers: adminHeaders,
      });
      const chats = await chatsRes.json();
      if (!Array.isArray(chats)) return { success: true, chats: [] };

      const result = [];
      for (const chat of chats) {
        const msgsRes = await fetch(`${url}/rest/v1/messages?chat_id=eq.${encodeURIComponent(chat.id)}&select=*&order=id.asc`, {
          headers: adminHeaders,
        });
        const messages = await msgsRes.json();
        result.push({
          id: chat.id,
          title: chat.title,
          isPinned: chat.is_pinned || false,
          messages: Array.isArray(messages) ? messages : [],
        });
      }

      return { success: true, chats: result };
    } catch (err: any) {
      this.logger.error(`Erro ao buscar histórico do Supabase: ${err.message}`);
      return { success: false, chats: [] };
    }
  }

  async clearAllChats(userEmail?: string) {
    try {
      if (!userEmail) {
        return { success: false, message: 'E-mail do usuário não fornecido.' };
      }
      const url = this.supabaseService.getUrl();
      const key = this.supabaseService.getKey();
      const serviceKey = process.env.SUPABASE_SERVICE_ROLE_KEY || key;
      const adminHeaders: Record<string, string> = { 'apikey': key };
      if (serviceKey && serviceKey.split('.').length === 3) {
        adminHeaders['Authorization'] = `Bearer ${serviceKey}`;
      }

      const chatsRes = await fetch(`${url}/rest/v1/chats?email=eq.${encodeURIComponent(userEmail)}&select=id`, {
        headers: adminHeaders,
      });
      const chats = await chatsRes.json();
      if (Array.isArray(chats)) {
        for (const chat of chats) {
          await fetch(`${url}/rest/v1/messages?chat_id=eq.${encodeURIComponent(chat.id)}`, {
            method: 'DELETE',
            headers: adminHeaders,
          });
        }
        await fetch(`${url}/rest/v1/chats?email=eq.${encodeURIComponent(userEmail)}`, {
          method: 'DELETE',
          headers: adminHeaders,
        });
      }

      this.logger.log(`Histórico limpo no Supabase apenas para o usuário: ${userEmail}`);
      return { success: true };
    } catch (err: any) {
      this.logger.error(`Erro ao limpar histórico no Supabase: ${err.message}`);
      return { success: false, message: err.message };
    }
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
    const buffer = await Packer.toBuffer(doc);
    return `data:application/vnd.openxmlformats-officedocument.wordprocessingml.document;base64,${buffer.toString('base64')}`;
  }

  private generateXlsx(title: string, text: string): string {
    const wb = XLSX.utils.book_new();
    const rows = text.split('\n').map(line => [line]);
    const ws = XLSX.utils.aoa_to_sheet([[title], [], ...rows]);
    XLSX.utils.book_append_sheet(wb, ws, 'Dados');
    const buffer = XLSX.write(wb, { type: 'buffer', bookType: 'xlsx' });
    return `data:application/vnd.openxmlformats-officedocument.spreadsheetml.sheet;base64,${buffer.toString('base64')}`;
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

  private async callOpenRouterVision(prompt: string, imageBase64: string, apiKey: string): Promise<string | null> {
    const url = 'https://openrouter.ai/api/v1/chat/completions';
    const cleanB64 = imageBase64.includes(',') ? imageBase64.substring(imageBase64.indexOf(',') + 1) : imageBase64;
    const dataUrl = imageBase64.startsWith('data:') ? imageBase64 : `data:image/jpeg;base64,${cleanB64}`;

    const response = await fetch(url, {
      method: 'POST',
      headers: {
        'Authorization': `Bearer ${apiKey}`,
        'Content-Type': 'application/json',
        'HTTP-Referer': 'https://othoapp.onrender.com',
        'X-Title': 'Otho AI',
      },
      body: JSON.stringify({
        model: 'nvidia/nemotron-3.5-super-vl:free',
        messages: [
          {
            role: 'user',
            content: [
              { type: 'text', text: (!prompt || prompt.trim() === '') ? 'Descreva e analise esta imagem.' : prompt },
              { type: 'image_url', image_url: { url: dataUrl } },
            ],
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
    return data?.choices?.[0]?.message?.content || null;
  }

  private async callOpenRouterImage(prompt: string, apiKey: string): Promise<ChatResponseData | null> {
    let rawImageUrl: string | null = null;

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
      this.logger.warn(`OpenRouter /images/generations recraft falhou: ${e.message}`);
    }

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
