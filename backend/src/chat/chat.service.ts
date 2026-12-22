import { Injectable, Logger } from '@nestjs/common';
import PDFDocument from 'pdfkit';
import { Document, Packer, Paragraph, TextRun } from 'docx';
import * as XLSX from 'xlsx';
import * as crypto from 'crypto';
import { SupabaseService } from '../supabase/supabase.service';
import { DatabaseService } from '../database/database.service';
import { S3StorageService } from '../s3/s3.service';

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

  constructor(
    private readonly supabaseService: SupabaseService,
    private readonly databaseService: DatabaseService,
    private readonly s3StorageService: S3StorageService,
  ) {}

  private async safeJson(res: Response): Promise<any> {
    try {
      const text = await res.text();
      if (!text || typeof text !== 'string' || text.trim().length === 0) {
        return {};
      }
      return JSON.parse(text.trim());
    } catch (e: any) {
      this.logger.warn(`Aviso ao converter JSON (chat.service): ${e.message}`);
      return {};
    }
  }

  private emailToUuid(email: string): string {
    const cleanEmail = (email || 'default@email.com').trim().toLowerCase();
    const hash = crypto.createHash('md5').update(cleanEmail).digest('hex');
    return `${hash.substring(0,8)}-${hash.substring(8,12)}-${hash.substring(12,16)}-${hash.substring(16,20)}-${hash.substring(20,32)}`;
  }

  private ensureUuid(id: string): string {
    if (!id || typeof id !== 'string') return crypto.randomUUID();
    const uuidRegex = /^[0-9a-f]{8}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{12}$/i;
    if (uuidRegex.test(id)) {
      return id;
    }
    const hash = crypto.createHash('md5').update(id).digest('hex');
    return `${hash.substring(0,8)}-${hash.substring(8,12)}-${hash.substring(12,16)}-${hash.substring(16,20)}-${hash.substring(20,32)}`;
  }

  private async extractTextFromDocument(base64Data: string, fileName?: string, mimeType?: string): Promise<string | null> {
    if (!base64Data) return null;
    try {
      const rawB64 = base64Data.includes(',') ? base64Data.split(',')[1] : base64Data;
      const cleanB64 = rawB64.replace(/[^A-Za-z0-9+/=]/g, '');
      const buffer = Buffer.from(cleanB64, 'base64');
      if (buffer.length === 0) return null;

      const lowerName = (fileName || '').toLowerCase();
      const lowerMime = (mimeType || '').toLowerCase();

      // TXT / CSV / JSON / Markdown
      if (lowerMime.startsWith('text/') || lowerName.endsWith('.txt') || lowerName.endsWith('.csv') || lowerName.endsWith('.json') || lowerName.endsWith('.md')) {
        return buffer.toString('utf-8');
      }

      // PDF
      if (lowerMime.includes('pdf') || lowerName.endsWith('.pdf')) {
        try {
          const pdfParse = require('pdf-parse');
          const parsed = await pdfParse(buffer);
          if (parsed && parsed.text && parsed.text.trim().length > 10) {
            return parsed.text.trim();
          } else {
            return `[Documento PDF digitalizado ou contendo imagens. O sistema tentou extrair o texto mas encontrou conteúdo escasso. Análise visual/OCR recomendada.]`;
          }
        } catch (pdfErr: any) {
          this.logger.error(`pdf-parse error: ${pdfErr.message}`);
        }
      }

      // DOCX
      if (lowerName.endsWith('.docx') || lowerMime.includes('wordprocessingml')) {
        try {
          const mammoth = require('mammoth');
          const result = await mammoth.extractRawText({ buffer });
          if (result && result.value && result.value.trim().length > 0) {
            return result.value.trim();
          }
        } catch (docxErr: any) {
          this.logger.error(`mammoth error: ${docxErr.message}`);
        }
      }

      // XLSX / XLS
      if (lowerName.endsWith('.xlsx') || lowerName.endsWith('.xls') || lowerMime.includes('spreadsheetml')) {
        try {
          const XLSX = require('xlsx');
          const workbook = XLSX.read(buffer, { type: 'buffer' });
          let sheetText = '';
          for (const sheetName of workbook.SheetNames) {
            const sheet = workbook.Sheets[sheetName];
            sheetText += `--- Planilha: ${sheetName} ---\n` + XLSX.utils.sheet_to_txt(sheet) + '\n';
          }
          if (sheetText.trim().length > 0) {
            return sheetText.trim();
          }
        } catch (xlsxErr: any) {
          this.logger.error(`xlsx error: ${xlsxErr.message}`);
        }
      }

      // PPTX / PPT
      if (lowerName.endsWith('.pptx') || lowerName.endsWith('.ppt') || lowerMime.includes('presentationml')) {
        try {
          const str = buffer.toString('utf-8');
          const matches = str.match(/<a:t[^>]*>(.*?)<\/a:t>/g);
          if (matches && matches.length > 0) {
            const texts = matches.map(m => m.replace(/<[^>]+>/g, ''));
            return `--- Conteúdo da Apresentação (PPTX) ---\n` + texts.join('\n');
          }
        } catch (pptxErr: any) {
          this.logger.error(`pptx error: ${pptxErr.message}`);
        }
      }

      // Fallback: UTF-8 string text
      const str = buffer.toString('utf-8');
      if (str && str.trim().length > 0 && !str.includes('\uFFFD')) {
        return str.trim();
      }

      return null;
    } catch (err: any) {
      this.logger.error(`Error extracting document text: ${err.message}`);
      return null;
    }
  }

  async handleMessage(
    message: string,
    imageBase64?: string,
    chatId?: string,
    userEmail?: string,
    aiId?: string,
    userToken?: string,
    imageBase64List?: string[],
    reqFileName?: string,
    reqFileType?: string,
    reqMimeType?: string,
    reqFileSize?: string,
    fileBase64?: string
  ): Promise<ChatResponseData> {
    const openRouterApiKey = (process.env.Open_Router || process.env.OPENROUTER_API_KEY || '').trim();

    if (!openRouterApiKey || openRouterApiKey === '' || openRouterApiKey.includes('sua_chave')) {
      this.logger.error('Open_Router API key não configurada no backend.');
      return {
        reply: 'A chave da API OpenRouter (Open_Router) não está configurada no servidor backend. Adicione a chave nas Environment Variables do Render.',
        timestamp: new Date().toISOString(),
      };
    }

    const cleanMessage = (message || '').trim();

    let extractedDocText: string | null = null;
    let hasDocAttachment = false;

    const documentPayload = fileBase64 || (reqFileName ? imageBase64 : null);
    if (documentPayload && (reqFileName || reqMimeType || reqFileType)) {
      hasDocAttachment = true;
      extractedDocText = await this.extractTextFromDocument(documentPayload, reqFileName, reqMimeType);
    }

    let imagesToProcess: string[] = [];
    if (!hasDocAttachment) {
      if (Array.isArray(imageBase64List)) {
        imagesToProcess = imageBase64List.filter(Boolean);
      } else if (typeof imageBase64List === 'string' && (imageBase64List as string).trim().length > 0) {
        imagesToProcess = (imageBase64List as string).split(',').map(s => s.trim()).filter(Boolean);
      } else if (imageBase64 && !reqFileName) {
        if (imageBase64.includes(',') && imageBase64.length > 500) {
          imagesToProcess = imageBase64.split(',').map(s => s.trim()).filter(Boolean);
        } else {
          imagesToProcess = [imageBase64];
        }
      }
    }

    if (!cleanMessage && imagesToProcess.length === 0 && !hasDocAttachment) {
      return {
        reply: 'Por favor, envie uma mensagem válida, arquivo ou imagem.',
        timestamp: new Date().toISOString(),
      };
    }

    const activeChatId = this.ensureUuid(chatId || crypto.randomUUID());
    const userId = this.emailToUuid(userEmail || 'usuario@email.com');
    const chatTitle = cleanMessage.length > 28 ? cleanMessage.substring(0, 25) + '...' : (cleanMessage || reqFileName || 'Nova conversa');

    const uploadedImageUrls: string[] = [];

    for (let i = 0; i < imagesToProcess.length; i++) {
      const imgB64 = imagesToProcess[i];
      if (imgB64 && imgB64.length > 0) {
        if (imgB64.startsWith('http://') || imgB64.startsWith('https://') || imgB64.startsWith('data:')) {
          uploadedImageUrls.push(imgB64);
        } else if (imgB64.length > 50) {
          uploadedImageUrls.push(`data:image/jpeg;base64,${imgB64}`);
        }
      }
    }

    const formattedImgUrl = hasDocAttachment
      ? null
      : (uploadedImageUrls.length > 0 ? uploadedImageUrls.join(',') : null);

    // 1. Garantir que a coluna image_url existe em chat_messages e salvar conversa e mensagem do usuário
    try {
      await this.databaseService.query(`ALTER TABLE chat_messages ADD COLUMN IF NOT EXISTS image_url TEXT;`);

      await this.databaseService.query(
        `INSERT INTO chat_conversations (id, user_id, title, updated_at)
         VALUES ($1, $2, $3, NOW())
         ON CONFLICT (id) DO UPDATE SET updated_at = NOW()`,
        [activeChatId, userId, chatTitle]
      );

      await this.databaseService.query(
        `INSERT INTO chat_messages (conversation_id, role, content, image_url)
         VALUES ($1, 'user', $2, $3)`,
        [activeChatId, cleanMessage || `[Anexo: ${reqFileName || 'arquivo'}]`, formattedImgUrl]
      );
    } catch (dbErr: any) {
      this.logger.error(`Erro ao salvar mensagem do usuário no Neon: ${dbErr.message}`);
    }

    // 2. Construir histórico multimodal completo de mensagens para o OpenRouter
    let openRouterMessages: any[] = [
      {
        role: 'system',
        content: 'Você é o Otho, um assistente de IA extremamente inteligente, amigável e direto. IMPORTANTE: Você DEVE identificar o idioma da mensagem do usuário e responder SEMPRE EXATAMENTE NO MESMO IDIOMA em que o usuário escreveu (por exemplo, se o usuário escrever em inglês, responda em inglês; se em espanhol, responda em espanhol; se em português, responda em português; e assim por diante para qualquer idioma). Você tem acesso ao histórico completo da conversa, a todos os documentos anexados e a todas as imagens enviadas anteriormente pelo usuário.'
      }
    ];

    try {
      const historyRes = await this.databaseService.query(
        `SELECT role, content, image_url
         FROM chat_messages
         WHERE conversation_id = $1
         ORDER BY created_at ASC`,
        [activeChatId]
      );

      for (const row of historyRes.rows) {
        const role = row.role === 'user' ? 'user' : 'assistant';
        const content = row.content || '';
        const imgUrl = row.image_url;

        if (imgUrl && imgUrl.trim().length > 0) {
          const urls = imgUrl.split(',');
          const contentParts: any[] = [{ type: 'text', text: content || 'Analise esta(s) imagem(ns).' }];
          for (const u of urls) {
            const trimmed = u.trim();
            if (!trimmed) continue;
            const cleanB64 = trimmed.includes(',') ? trimmed.split(',')[1] : trimmed;
            const dataUrl = trimmed.startsWith('data:') ? trimmed : (trimmed.startsWith('http') ? trimmed : `data:image/jpeg;base64,${cleanB64}`);
            contentParts.push({ type: 'image_url', image_url: { url: dataUrl } });
          }
          openRouterMessages.push({
            role: role,
            content: contentParts
          });
        } else {
          openRouterMessages.push({
            role: role,
            content: content
          });
        }
      }
    } catch (histErr: any) {
      this.logger.error(`Erro ao recuperar histórico multimodal: ${histErr.message}`);
      // Fallback
      const fallbackContent: any[] = [{ type: 'text', text: cleanMessage }];
      if (formattedImgUrl) {
        const urls = formattedImgUrl.split(',');
        for (const u of urls) {
          const trimmed = u.trim();
          if (!trimmed) continue;
          fallbackContent.push({ type: 'image_url', image_url: { url: trimmed } });
        }
      }
      openRouterMessages.push({
        role: 'user',
        content: fallbackContent
      });
    }

    // Injetar o texto do documento anexado para leitura da IA
    if (extractedDocText && extractedDocText.trim().length > 0) {
      openRouterMessages.push({
        role: 'user',
        content: `[CONTEÚDO DO DOCUMENTO ANEXADO PELO USUÁRIO (${reqFileName || 'documento'})]:\n\n--- INÍCIO DO DOCUMENTO ---\n${extractedDocText.substring(0, 15000)}\n--- FIM DO DOCUMENTO ---\n\nPergunta/Instrução do usuário: ${cleanMessage || 'Por favor, leia, analise e resuma este documento.'}`
      });
    } else if (hasDocAttachment && (!extractedDocText || extractedDocText.trim().length === 0)) {
      openRouterMessages.push({
        role: 'user',
        content: `[AVISO: O usuário anexou o documento "${reqFileName || 'arquivo'}", mas o conteúdo não pôde ser extraído ou está vazio. Informe o usuário educadamente que o documento não pôde ser lido e peça para verificar o arquivo.]\n\nPergunta do usuário: ${cleanMessage}`
      });
    }

    let responseData: ChatResponseData | null = null;

    // 3. Verificar pedido de documento
    const docTypeRequested = this.detectDocumentCreationType(cleanMessage);
    if (docTypeRequested) {
      try {
        responseData = await this.handleDocumentCreation(cleanMessage, docTypeRequested, openRouterApiKey);
      } catch (err: any) {}
    }

    // 4. Verificar pedido de imagem (recraft)
    const isImageRequest = this.isImageIntent(cleanMessage, imageBase64);
    if (!responseData && isImageRequest && !imageBase64 && imagesToProcess.length === 0) {
      try {
        responseData = await this.callOpenRouterImage(cleanMessage, openRouterApiKey);
      } catch (err: any) {}
    }

    // 5. Chamada ao OpenRouter
    if (!responseData) {
      const modelsToTry = imagesToProcess.length > 0
        ? [
            'nvidia/nemotron-3.5-super-vl:free',
            'google/gemini-2.0-flash-exp:free',
            'openai/gpt-4o-mini'
          ]
        : [
            'nvidia/nemotron-3.5-super-vl:free',
            'heygen/heygen-voice-1-turbo:free'
          ];

      for (const modelName of modelsToTry) {
        try {
          const response = await fetch('https://openrouter.ai/api/v1/chat/completions', {
            method: 'POST',
            headers: {
              'Authorization': `Bearer ${openRouterApiKey}`,
              'Content-Type': 'application/json',
              'HTTP-Referer': 'https://othoapp.onrender.com',
              'X-Title': 'Otho Chat AI',
            },
            body: JSON.stringify({
              model: modelName,
              messages: openRouterMessages,
            }),
          });

          if (!response.ok) continue;

          const data: any = await this.safeJson(response);
          const replyText = data.choices?.[0]?.message?.content || '';
          if (replyText) {
            const imageUrl = this.extractUrlFromMarkdown(replyText);
            responseData = {
              reply: replyText.trim(),
              imageUrl: imageUrl || undefined,
              type: imageUrl ? 'image' : 'text',
              timestamp: new Date().toISOString(),
            };
            break;
          }
        } catch (err: any) {
          // try next model
        }
      }

      if (!responseData) {
        responseData = {
          reply: 'Não foi possível obter resposta do modelo de IA no momento.',
          timestamp: new Date().toISOString(),
        };
      }
    }

    // 6. Salvar resposta da IA no Neon PostgreSQL e sincronizar com Storage S3 e Library
    if (responseData) {
      if (responseData.imageBase64 && responseData.imageBase64.length > 50) {
        try {
          const s3AiUrl = await this.s3StorageService.uploadBase64(responseData.imageBase64, `library/ai/${userEmail || 'default'}`, 'generated_image.png');
          if (s3AiUrl) {
            responseData.imageUrl = s3AiUrl;
          }
        } catch (_e) {}
      }

      try {
        await this.databaseService.query(
          `INSERT INTO chat_messages (conversation_id, role, content, image_url)
           VALUES ($1, 'assistant', $2, $3)`,
          [activeChatId, responseData.reply, responseData.imageUrl || null]
        );
        this.logger.log(`Conversa ${activeChatId} atualizada com resposta da IA no Neon.`);
      } catch (dbErr: any) {
        this.logger.error(`Erro ao salvar resposta da IA no Neon: ${dbErr.message}`);
      }
    }

    return responseData;
  }

  async deleteChat(chatId: string) {
    try {
      const uuid = this.ensureUuid(chatId);

      const msgRes = await this.databaseService.query(
        `SELECT image_url FROM chat_messages WHERE conversation_id = $1`,
        [uuid]
      );
      for (const row of msgRes.rows) {
        if (row.image_url && !row.image_url.startsWith('data:')) {
          await this.s3StorageService.deleteObject(row.image_url);
        }
      }

      await this.databaseService.query(`DELETE FROM chat_conversations WHERE id = $1`, [uuid]);
      this.logger.log(`Chat ${chatId} e seus arquivos associados apagados do Neon e do Cloudflare R2 com sucesso.`);
      return { success: true };
    } catch (err: any) {
      this.logger.error(`Erro ao deletar chat no Neon/R2: ${err.message}`);
      return { success: false, message: err.message };
    }
  }

  async updateChat(chatId: string, title?: string, isPinned?: boolean, userEmail?: string) {
    try {
      const uuid = this.ensureUuid(chatId);
      if (title !== undefined) {
        await this.databaseService.query(
          `UPDATE chat_conversations SET title = $1, updated_at = NOW() WHERE id = $2`,
          [title, uuid]
        );
      }
      this.logger.log(`Chat ${chatId} atualizado no Neon PostgreSQL.`);
      return { success: true, message: 'Conversa atualizada no Neon' };
    } catch (err: any) {
      this.logger.error(`Erro ao atualizar chat no Neon: ${err.message}`, err.stack);
      return { success: false, message: err.message };
    }
  }

  async getUserConversations(userEmail: string) {
    try {
      if (!userEmail) return [];
      const userId = this.emailToUuid(userEmail);
      const res = await this.databaseService.query(
        `SELECT id, user_id as "userId", title, false as "isPinned", created_at as "createdAt", updated_at as "updatedAt"
         FROM chat_conversations
         WHERE user_id = $1
         ORDER BY updated_at DESC`,
        [userId]
      );
      return res.rows;
    } catch (err: any) {
      this.logger.error(`Erro ao buscar conversas no Neon: ${err.message}`);
      return [];
    }
  }

  async getMessages(chatId: string) {
    try {
      const uuid = this.ensureUuid(chatId);
      const res = await this.databaseService.query(
        `SELECT id, conversation_id as "conversationId", role, content, image_url as "imageUrl", created_at as timestamp
         FROM chat_messages
         WHERE conversation_id = $1
         ORDER BY created_at ASC`,
        [uuid]
      );
      return res.rows.map(row => ({
        id: row.id,
        conversationId: row.conversationId,
        isUser: row.role === 'user',
        text: row.content,
        imageUrl: row.imageUrl,
        timestamp: row.timestamp
      }));
    } catch (err: any) {
      this.logger.error(`Erro ao buscar mensagens no Neon: ${err.message}`);
      return [];
    }
  }

  async getUserChatHistory(userEmail: string) {
    try {
      if (!userEmail) return { success: false, chats: [] };
      const conversations = await this.getUserConversations(userEmail);
      const result = [];
      for (const chat of conversations) {
        const messages = await this.getMessages(chat.id);
        result.push({
          id: chat.id,
          title: chat.title,
          isPinned: chat.isPinned || false,
          messages: messages,
        });
      }
      return { success: true, chats: result };
    } catch (err: any) {
      this.logger.error(`Erro ao buscar histórico do Neon: ${err.message}`);
      return { success: false, chats: [] };
    }
  }

  async clearAllChats(userEmail?: string) {
    try {
      if (userEmail && userEmail.trim().length > 0) {
        const userId = this.emailToUuid(userEmail);
        await this.databaseService.query(`DELETE FROM chat_conversations WHERE user_id = $1`, [userId]);
        this.logger.log(`Histórico limpo no Neon PostgreSQL para: ${userEmail}`);
      }
      return { success: true };
    } catch (err: any) {
      this.logger.error(`Erro ao limpar histórico no Neon: ${err.message}`);
      return { success: false, message: err.message };
    }
  }

  async getDebugSchema() {
    try {
      const res = await this.databaseService.query(
        `SELECT table_name, column_name, data_type
         FROM information_schema.columns
         WHERE table_schema = 'public'
         ORDER BY table_name, ordinal_position`
      );
      return { success: true, columns: res.rows };
    } catch (err: any) {
      return { success: false, error: err.message };
    }
  }

  private isImageIntent(message: string, imageBase64?: string): boolean {
    const lower = (message || '').toLowerCase();
    const keywords = [
      'crie uma imagem', 'gere uma imagem', 'cria uma imagem', 'gera uma imagem',
      'crie um', 'gere um', 'cria um', 'gera um',
      'desenhe', 'desenha', 'faça um', 'faca um', 'crie um desenho',
      'crie uma arte', 'crie um logo', 'crie uma ilustração', 'gerar imagem',
      'criar imagem', 'generate image', 'draw', 'create image', 'make a picture',
      'foto de', 'imagem de', 'desenho de', 'ilustração de', 'paisagem', 'foto', 'arte', 'logo', 'carro', 'recraft'
    ];
    const imageNouns = ['imagem', 'foto', 'desenho', 'arte', 'logo', 'pintura', 'ilustração', 'ilustracao', 'paisagem', 'retrato'];
    const hasNoun = imageNouns.some(n => lower.includes(n));
    const hasIntent = ['crie', 'gere', 'gerar', 'criar', 'desenhe', 'desenha', 'faça', 'faca', 'mostre', 'quero'].some(i => lower.includes(i));

    return keywords.some(kw => lower.includes(kw)) || (hasIntent && hasNoun);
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
      try {
        const doc = new PDFDocument({ margin: 50 });
        const buffers: Buffer[] = [];
        doc.on('data', (chunk: Buffer) => buffers.push(chunk));
        doc.on('end', () => {
          const pdfBuffer = Buffer.concat(buffers);
          resolve(`data:application/pdf;base64,${pdfBuffer.toString('base64')}`);
        });
        doc.fontSize(20).text(title, { align: 'center' });
        doc.moveDown(1.5);
        doc.fontSize(12).text(text, { align: 'justify' });
        doc.end();
      } catch (e) {
        reject(e);
      }
    });
  }

  private async generateDocx(title: string, text: string): Promise<string> {
    const doc = new Document({
      sections: [
        {
          properties: {},
          children: [
            new Paragraph({
              children: [new TextRun({ text: title, bold: true, size: 32 })],
            }),
            new Paragraph({
              children: [new TextRun({ text: '\n' })],
            }),
            new Paragraph({
              children: [new TextRun({ text: text, size: 24 })],
            }),
          ],
        },
      ],
    });
    const buffer = await Packer.toBuffer(doc);
    return `data:application/vnd.openxmlformats-officedocument.wordprocessingml.document;base64,${buffer.toString('base64')}`;
  }

  private generateXlsx(title: string, text: string): string {
    const lines = text.split('\n').filter(l => l.trim().length > 0);
    const data = lines.map(line => [line]);
    const worksheet = XLSX.utils.aoa_to_sheet([[title], [], ...data]);
    const workbook = XLSX.utils.book_new();
    XLSX.utils.book_append_sheet(workbook, worksheet, 'Documento');
    const buffer = XLSX.write(workbook, { type: 'buffer', bookType: 'xlsx' });
    return `data:application/vnd.openxmlformats-officedocument.spreadsheetml.sheet;base64,${buffer.toString('base64')}`;
  }

  private async callOpenRouterImage(prompt: string, apiKey: string): Promise<ChatResponseData | null> {
    const modelsToTry = [
      'black-forest-labs/flux-schnell:free',
      'recraft-ai/recraft-v3',
      'stabilityai/stable-diffusion-3-medium',
      'recraft/recraft-v4.1-flash-v2:free'
    ];

    for (const model of modelsToTry) {
      try {
        const response = await fetch('https://openrouter.ai/api/v1/chat/completions', {
          method: 'POST',
          headers: {
            'Authorization': `Bearer ${apiKey}`,
            'Content-Type': 'application/json',
            'HTTP-Referer': 'https://othoapp.onrender.com',
            'X-Title': 'Otho Chat AI',
          },
          body: JSON.stringify({
            model: model,
            messages: [{ role: 'user', content: prompt }],
          }),
        });

        if (!response.ok) {
          continue;
        }

        const data: any = await this.safeJson(response);
        const content = data.choices?.[0]?.message?.content || '';
        const imageUrl = this.extractUrlFromMarkdown(content) || (content.startsWith('http') ? content.trim() : null);

        if (imageUrl) {
          return {
            reply: 'Sua imagem foi gerada com sucesso!',
            imageUrl: imageUrl,
            type: 'image',
            timestamp: new Date().toISOString(),
          };
        }
      } catch (e) {
        // try next model
      }
    }

    // Fallback guaranteed image generator URL
    const encodedPrompt = encodeURIComponent(prompt);
    const fallbackUrl = `https://image.pollinations.ai/prompt/${encodedPrompt}?width=1024&height=1024&nologo=true`;
    return {
      reply: 'Sua imagem foi gerada com sucesso!',
      imageUrl: fallbackUrl,
      type: 'image',
      timestamp: new Date().toISOString(),
    };
  }

  private async callOpenRouterVision(prompt: string, imageBase64: string, apiKey: string): Promise<string | null> {
    const cleanB64 = imageBase64.includes(',') ? imageBase64.split(',')[1] : imageBase64;
    const imageUrl = `data:image/jpeg;base64,${cleanB64}`;
    const response = await fetch('https://openrouter.ai/api/v1/chat/completions', {
      method: 'POST',
      headers: {
        'Authorization': `Bearer ${apiKey}`,
        'Content-Type': 'application/json',
        'HTTP-Referer': 'https://othoapp.onrender.com',
        'X-Title': 'Otho Chat AI',
      },
      body: JSON.stringify({
        model: 'nvidia/nemotron-3.5-super-vl:free',
        messages: [
          {
            role: 'user',
            content: [
              { type: 'text', text: prompt || 'Analise e descreva esta imagem em detalhes em português.' },
              { type: 'image_url', image_url: { url: imageUrl } }
            ]
          }
        ],
      }),
    });
    if (!response.ok) {
      const errText = await response.text();
      throw new Error(`OpenRouter Vision error (${response.status}): ${errText}`);
    }
    const data: any = await this.safeJson(response);
    return data.choices?.[0]?.message?.content || null;
  }

  private async callOpenRouterText(prompt: string, modelName: string, apiKey: string): Promise<string | null> {
    const models = ['heygen/heygen-voice-1-turbo:free', modelName, 'nvidia/nemotron-3.5-super-vl:free'];
    for (const m of models) {
      try {
        const response = await fetch('https://openrouter.ai/api/v1/chat/completions', {
          method: 'POST',
          headers: {
            'Authorization': `Bearer ${apiKey}`,
            'Content-Type': 'application/json',
            'HTTP-Referer': 'https://othoapp.onrender.com',
            'X-Title': 'Otho ID App',
          },
          body: JSON.stringify({
            model: m,
            messages: [
              {
                role: 'system',
                content: 'Você é o Otho, um assistente de IA extremamente inteligente, amigável e direto. IMPORTANTE: Responda SEMPRE no mesmo idioma em que o usuário escreveu a mensagem.'
              },
              {
                role: 'user',
                content: prompt
              }
            ],
          }),
        });
        if (response.ok) {
          const data: any = await this.safeJson(response);
          const content = data.choices?.[0]?.message?.content;
          if (content) return content;
        }
      } catch (e) {}
    }
    return null;
  }

  private extractUrlFromMarkdown(text: string): string | null {
    if (!text) return null;
    const urlMatch = text.match(/https?:\/\/[^\s\)\"]+/);
    return urlMatch ? urlMatch[0] : null;
  }
}
