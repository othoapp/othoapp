import { Injectable, Logger } from '@nestjs/common';
import PDFDocument from 'pdfkit';
import { Document, Packer, Paragraph, TextRun } from 'docx';
import * as XLSX from 'xlsx';
import * as crypto from 'crypto';
import { S3Client, PutObjectCommand } from '@aws-sdk/client-s3';
import { SupabaseService } from '../supabase/supabase.service';
import { DatabaseService } from '../database/database.service';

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
  ) {}

  private getS3Client(): { s3: S3Client; bucketName: string } | null {
    const bucketName = process.env.AWS_S3_BUCKET_NAME || process.env.AWS_BUCKET_NAME || process.env.S3_BUCKET_NAME || '';
    const accessKeyId = process.env.AWS_ACCESS_KEY_ID || process.env.AWS_KEY_ID || process.env.S3_ACCESS_KEY_ID || '';
    const secretAccessKey = process.env.AWS_SECRET_ACCESS_KEY || process.env.AWS_SECRET_KEY || process.env.S3_SECRET_ACCESS_KEY || '';
    const region = process.env.AWS_REGION || process.env.AWS_DEFAULT_REGION || 'us-east-1';
    const endpoint = process.env.AWS_S3_ENDPOINT || process.env.S3_ENDPOINT || undefined;

    if (!bucketName || !accessKeyId || !secretAccessKey) {
      return null;
    }

    const s3 = new S3Client({
      region,
      credentials: {
        accessKeyId,
        secretAccessKey,
      },
      ...(endpoint ? { endpoint, forcePathStyle: true } : {}),
    });

    return { s3, bucketName };
  }

  private async uploadBase64ToS3(base64Data: string, folder: string, fileName: string): Promise<string | null> {
    const s3Config = this.getS3Client();
    if (!s3Config || !base64Data) return null;

    try {
      const rawB64 = base64Data.includes(',') ? base64Data.split(',')[1] : base64Data;
      const cleanBase64 = rawB64.replace(/[^A-Za-z0-9+/=]/g, '');
      const buffer = Buffer.from(cleanBase64, 'base64');
      if (buffer.length === 0) return null;

      const safeFolder = folder.replace(/[^a-zA-Z0-9_/]/g, '_');
      const safeName = fileName.replace(/[^a-zA-Z0-9._-]/g, '_');
      const objectKey = `${safeFolder}/${Date.now()}_${safeName}`;

      const contentType = base64Data.startsWith('data:image/png') ? 'image/png'
        : base64Data.startsWith('data:image/webp') ? 'image/webp'
        : base64Data.startsWith('data:application/pdf') ? 'application/pdf'
        : 'image/jpeg';

      await s3Config.s3.send(
        new PutObjectCommand({
          Bucket: s3Config.bucketName,
          Key: objectKey,
          Body: buffer,
          ContentType: contentType,
        })
      );

      const region = process.env.AWS_REGION || 'us-east-1';
      const fileUrl = process.env.AWS_S3_PUBLIC_URL
        ? `${process.env.AWS_S3_PUBLIC_URL}/${objectKey}`
        : `https://${s3Config.bucketName}.s3.${region}.amazonaws.com/${objectKey}`;

      this.logger.log(`Sucesso no upload S3 (${s3Config.bucketName}): ${fileUrl}`);
      return fileUrl;
    } catch (err: any) {
      this.logger.error(`Erro ao enviar para S3: ${err.message}`);
      return null;
    }
  }

  private emailToUuid(email: string): string {
    const hash = crypto.createHash('md5').update(email || 'default@email.com').digest('hex');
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

  async handleMessage(message: string, imageBase64?: string, chatId?: string, userEmail?: string, aiId?: string, userToken?: string): Promise<ChatResponseData> {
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

    const activeChatId = this.ensureUuid(chatId || crypto.randomUUID());
    const userId = this.emailToUuid(userEmail || 'usuario@email.com');
    const chatTitle = cleanMessage.length > 28 ? cleanMessage.substring(0, 25) + '...' : (cleanMessage || 'Nova conversa');

    let s3UserImgUrl: string | null = null;
    if (imageBase64 && imageBase64.length > 50) {
      s3UserImgUrl = await this.uploadBase64ToS3(imageBase64, `chat/user/${userEmail || 'default'}`, 'chat_image.jpg');
    }
    const formattedImgUrl = s3UserImgUrl || (imageBase64 ? (imageBase64.startsWith('data:') ? imageBase64 : `data:image/jpeg;base64,${imageBase64}`) : null);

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
        [activeChatId, cleanMessage, formattedImgUrl]
      );
    } catch (dbErr: any) {
      this.logger.error(`Erro ao salvar mensagem do usuário no Neon: ${dbErr.message}`);
    }

    // 2. Construir histórico multimodal completo de mensagens para o OpenRouter
    let openRouterMessages: any[] = [
      {
        role: 'system',
        content: 'Você é o Otho, um assistente de IA extremamente inteligente, amigável e direto. Responda em português de forma clara e útil. Você tem acesso ao histórico completo da conversa e a todas as imagens enviadas anteriormente pelo usuário.'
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
          const cleanB64 = imgUrl.includes(',') ? imgUrl.split(',')[1] : imgUrl;
          const dataUrl = imgUrl.startsWith('data:') ? imgUrl : `data:image/jpeg;base64,${cleanB64}`;
          openRouterMessages.push({
            role: role,
            content: [
              { type: 'text', text: content || 'Analise esta imagem.' },
              { type: 'image_url', image_url: { url: dataUrl } }
            ]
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
      openRouterMessages.push({
        role: 'user',
        content: formattedImgUrl ? [
          { type: 'text', text: cleanMessage },
          { type: 'image_url', image_url: { url: formattedImgUrl } }
        ] : cleanMessage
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
    if (!responseData && isImageRequest && !imageBase64) {
      try {
        responseData = await this.callOpenRouterImage(cleanMessage, openRouterApiKey);
      } catch (err: any) {}
    }

    // 5. Chamada ao OpenRouter utilizando o modelo solicitado heygen/heygen-voice-1-turbo:free com fallback para nemotron
    if (!responseData) {
      const modelsToTry = [
        'heygen/heygen-voice-1-turbo:free',
        'nvidia/nemotron-3.5-super-vl:free'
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

          const data: any = await response.json();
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
        const s3AiUrl = await this.uploadBase64ToS3(responseData.imageBase64, `chat/ai/${userEmail || 'default'}`, 'generated_image.png');
        if (s3AiUrl) {
          responseData.imageUrl = s3AiUrl;
        }
      }

      try {
        await this.databaseService.query(
          `INSERT INTO chat_messages (conversation_id, role, content, image_url)
           VALUES ($1, 'assistant', $2, $3)`,
          [activeChatId, responseData.reply, responseData.imageUrl || null]
        );
        this.logger.log(`Conversa ${activeChatId} atualizada com resposta da IA no Neon.`);

        if (userEmail && (formattedImgUrl || responseData.imageUrl || responseData.fileUrl)) {
          const mediaUrl = responseData.imageUrl || responseData.fileUrl || formattedImgUrl;
          if (mediaUrl) {
            await this.databaseService.query(`
              CREATE TABLE IF NOT EXISTS library_files (
                id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
                user_id VARCHAR(255) NOT NULL,
                folder_id VARCHAR(255),
                file_name VARCHAR(255) NOT NULL,
                file_type VARCHAR(100) NOT NULL,
                file_size BIGINT DEFAULT 0,
                file_url TEXT,
                object_key TEXT,
                badge_text VARCHAR(100),
                created_at TIMESTAMP WITH TIME ZONE DEFAULT NOW()
              );
            `);
            await this.databaseService.query(
              `INSERT INTO library_files (user_id, file_name, file_type, file_size, file_url)
               VALUES ($1, $2, $3, $4, $5)`,
              [userId, responseData.fileName || `Arquivo_${Date.now()}.png`, responseData.fileType || (responseData.imageUrl ? 'IMAGE' : 'PDF'), 1024 * 1024, mediaUrl]
            );
          }
        }
      } catch (dbErr: any) {
        this.logger.error(`Erro ao salvar resposta da IA no Neon: ${dbErr.message}`);
      }
    }

    return responseData;
  }

  async deleteChat(chatId: string) {
    try {
      const uuid = this.ensureUuid(chatId);
      await this.databaseService.query(`DELETE FROM chat_conversations WHERE id = $1`, [uuid]);
      this.logger.log(`Chat ${chatId} apagado do Neon PostgreSQL com sucesso.`);
      return { success: true };
    } catch (err: any) {
      this.logger.error(`Erro ao deletar chat no Neon: ${err.message}`);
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
      if (userEmail) {
        const userId = this.emailToUuid(userEmail);
        await this.databaseService.query(`DELETE FROM chat_conversations WHERE user_id = $1`, [userId]);
      } else {
        await this.databaseService.query(`DELETE FROM chat_conversations`);
      }
      this.logger.log('Histórico limpo no Neon PostgreSQL.');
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

        const data: any = await response.json();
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
    const data: any = await response.json();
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
                content: 'Você é o Otho, um assistente de IA extremamente inteligente, amigável e direto. Responda em português de forma clara e útil.'
              },
              {
                role: 'user',
                content: prompt
              }
            ],
          }),
        });
        if (response.ok) {
          const data: any = await response.json();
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
