# Integração Completa: Neon PostgreSQL & Neon Object Storage no Otho

Este documento descreve a arquitetura, o esquema de banco de dados, o código do backend Node.js (Render) e a integração do aplicativo Android (Otho).

---

## 1. Divisão de Responsabilidades

- **Supabase**: Exclusivamente responsável pela **Autenticação de Usuários** (login, cadastro e autenticação com Google).
- **Neon PostgreSQL**: Banco de dados relacional principal armazenando conversas, mensagens, anexos e metadados de arquivos da biblioteca.
- **Neon Object Storage (S3)**: Armazenamento físico seguro de binários (imagens, documentos, PDFs).
- **Render**: Servidor de API (Node.js/Express) que intermedeia o aplicativo e o Neon.
- **Aplicativo Android (Otho)**: Consome a API do Render via Retrofit em Kotlin.

---

## 2. Esquema do Banco de Dados (`schema.sql`) - Neon PostgreSQL

```sql
-- 1. Tabela de Conversas
CREATE TABLE IF NOT EXISTS chat_conversations (
    id VARCHAR(64) PRIMARY KEY,
    user_email VARCHAR(255) NOT NULL,
    title VARCHAR(255) NOT NULL,
    is_pinned BOOLEAN DEFAULT FALSE,
    created_at TIMESTAMP WITH TIME ZONE DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP WITH TIME ZONE DEFAULT CURRENT_TIMESTAMP
);

-- 2. Tabela de Mensagens
CREATE TABLE IF NOT EXISTS chat_messages (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    conversation_id VARCHAR(64) REFERENCES chat_conversations(id) ON DELETE CASCADE,
    is_user BOOLEAN NOT NULL,
    text TEXT,
    image_url TEXT,
    timestamp TIMESTAMP WITH TIME ZONE DEFAULT CURRENT_TIMESTAMP
);

-- 3. Tabela de Anexos das Conversas
CREATE TABLE IF NOT EXISTS chat_attachments (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    conversation_id VARCHAR(64) REFERENCES chat_conversations(id) ON DELETE CASCADE,
    message_id UUID REFERENCES chat_messages(id) ON DELETE CASCADE,
    file_name VARCHAR(255) NOT NULL,
    file_type VARCHAR(100) NOT NULL,
    file_size VARCHAR(50) NOT NULL,
    file_url TEXT NOT NULL,
    storage_key TEXT,
    created_at TIMESTAMP WITH TIME ZONE DEFAULT CURRENT_TIMESTAMP
);

-- 4. Tabela de Pastas da Biblioteca
CREATE TABLE IF NOT EXISTS library_folders (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    user_email VARCHAR(255) NOT NULL,
    name VARCHAR(255) NOT NULL,
    parent_id UUID REFERENCES library_folders(id) ON DELETE CASCADE,
    created_at TIMESTAMP WITH TIME ZONE DEFAULT CURRENT_TIMESTAMP
);

-- 5. Tabela de Arquivos da Biblioteca
CREATE TABLE IF NOT EXISTS library_files (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    user_email VARCHAR(255) NOT NULL,
    folder_id UUID REFERENCES library_folders(id) ON DELETE CASCADE,
    name VARCHAR(255) NOT NULL,
    file_type VARCHAR(50) NOT NULL,
    file_size VARCHAR(50) NOT NULL,
    file_url TEXT NOT NULL,
    storage_key TEXT,
    badge_text VARCHAR(50),
    created_at TIMESTAMP WITH TIME ZONE DEFAULT CURRENT_TIMESTAMP
);

-- Índices de Desempenho
CREATE INDEX IF NOT EXISTS idx_chat_conversations_user ON chat_conversations(user_email);
CREATE INDEX IF NOT EXISTS idx_chat_messages_conv ON chat_messages(conversation_id);
CREATE INDEX IF NOT EXISTS idx_chat_attachments_conv ON chat_attachments(conversation_id);
CREATE INDEX IF NOT EXISTS idx_library_files_user ON library_files(user_email);
CREATE INDEX IF NOT EXISTS idx_library_folders_user ON library_folders(user_email);
```

---

## 3. Servidor Backend Node.js (`server.js` no Render)

```javascript
const express = require('express');
const { Pool } = require('pg');
const { S3Client, PutObjectCommand, DeleteObjectCommand } = require('@aws-sdk/client-s3');
const cors = require('cors');

const app = express();
app.use(express.json({ limit: '50mb' }));
app.use(cors());

// Conexão Neon PostgreSQL com SSL e Connection Pooling
const pool = new Pool({
  connectionString: process.env.DATABASE_URL,
  ssl: { rejectUnauthorized: false },
  max: 20,
  idleTimeoutMillis: 30000,
  connectionTimeoutMillis: 5000,
});

// Neon Object Storage Client (S3-compatible)
const s3 = new S3Client({
  region: process.env.NEON_STORAGE_REGION || 'us-east-1',
  endpoint: process.env.NEON_STORAGE_ENDPOINT,
  credentials: {
    accessKeyId: process.env.NEON_STORAGE_KEY_ID,
    secretAccessKey: process.env.NEON_STORAGE_SECRET_KEY,
  },
});

// Listar Conversas do Usuário
app.get('/chat/conversations', async (req, res) => {
  const { userEmail } = req.query;
  try {
    const result = await pool.query(
      'SELECT id, user_email as "userEmail", title, is_pinned as "isPinned", created_at as "createdAt", updated_at as "updatedAt" FROM chat_conversations WHERE user_email = $1 ORDER BY is_pinned DESC, updated_at DESC',
      [userEmail]
    );
    res.json(result.rows);
  } catch (err) {
    res.status(500).json({ error: err.message });
  }
});

// Obter Mensagens de uma Conversa
app.get('/chat/:id/messages', async (req, res) => {
  const { id } = req.params;
  try {
    const result = await pool.query(
      'SELECT id, conversation_id as "conversationId", is_user as "isUser", text, image_url as "imageUrl", timestamp FROM chat_messages WHERE conversation_id = $1 ORDER BY timestamp ASC',
      [id]
    );
    res.json(result.rows);
  } catch (err) {
    res.status(500).json({ error: err.message });
  }
});

// Enviar Mensagem no Chat & Atualizar Conversa
app.post('/chat/message', async (req, res) => {
  const { message, imageBase64, chatId, userEmail } = req.body;
  const conversationId = chatId || String(Date.now());
  const email = userEmail || 'usuario@email.com';

  try {
    // 1. Garantir que a conversa existe
    await pool.query(
      `INSERT INTO chat_conversations (id, user_email, title, updated_at)
       VALUES ($1, $2, $3, NOW())
       ON CONFLICT (id) DO UPDATE SET updated_at = NOW()`,
      [conversationId, email, message.length > 28 ? message.substring(0, 25) + '...' : message]
    );

    // 2. Salvar mensagem do usuário
    let userImageUrl = null;
    if (imageBase64) {
      const buffer = Buffer.from(imageBase64, 'base64');
      const fileKey = `attachments/${conversationId}/${Date.now()}.jpg`;
      await s3.send(new PutObjectCommand({
        Bucket: process.env.NEON_STORAGE_BUCKET,
        Key: fileKey,
        Body: buffer,
        ContentType: 'image/jpeg'
      }));
      userImageUrl = `${process.env.NEON_STORAGE_PUBLIC_URL}/${fileKey}`;
    }

    await pool.query(
      'INSERT INTO chat_messages (conversation_id, is_user, text, image_url) VALUES ($1, true, $2, $3)',
      [conversationId, message, userImageUrl]
    );

    // 3. Resposta Simulação IA / Processamento
    const aiReply = `Otho respondeu a: "${message}"`;
    await pool.query(
      'INSERT INTO chat_messages (conversation_id, is_user, text) VALUES ($1, false, $2)',
      [conversationId, aiReply]
    );

    res.json({ reply: aiReply, imageUrl: null });
  } catch (err) {
    res.status(500).json({ error: err.message });
  }
});

// Renomear / Fixar Conversa
app.patch('/chat/:id', async (req, res) => {
  const { id } = req.params;
  const { title, isPinned } = req.body;

  try {
    if (title !== undefined) {
      await pool.query('UPDATE chat_conversations SET title = $1, updated_at = NOW() WHERE id = $2', [title, id]);
    }
    if (isPinned !== undefined) {
      await pool.query('UPDATE chat_conversations SET is_pinned = $1 WHERE id = $2', [isPinned, id]);
    }
    res.json({ success: true, message: 'Conversa atualizada com sucesso no Neon' });
  } catch (err) {
    res.status(500).json({ success: false, message: err.message });
  }
});

// Excluir Conversa
app.delete('/chat/:id', async (req, res) => {
  const { id } = req.params;
  try {
    await pool.query('DELETE FROM chat_conversations WHERE id = $1', [id]);
    res.status(200).send();
  } catch (err) {
    res.status(500).json({ error: err.message });
  }
});

// Biblioteca: Listar Arquivos
app.get('/library/files', async (req, res) => {
  const { userEmail } = req.query;
  try {
    const result = await pool.query(
      'SELECT id, user_email as "userEmail", folder_id as "folderId", name, file_type as "fileType", file_size as "fileSize", file_url as "fileUrl", storage_key as "storageKey", badge_text as "badgeText", created_at as "createdAt" FROM library_files WHERE user_email = $1 ORDER BY created_at DESC',
      [userEmail]
    );
    res.json(result.rows);
  } catch (err) {
    res.status(500).json({ error: err.message });
  }
});

// Biblioteca: Upload de Arquivo no Object Storage + Registro no Postgres
app.post('/library/upload', async (req, res) => {
  const { userEmail, name, fileType, fileSize, fileBase64, folderId, badgeText } = req.body;
  try {
    const buffer = Buffer.from(fileBase64, 'base64');
    const storageKey = `library/${userEmail}/${Date.now()}_${name}`;

    await s3.send(new PutObjectCommand({
      Bucket: process.env.NEON_STORAGE_BUCKET,
      Key: storageKey,
      Body: buffer,
      ContentType: fileType === 'PDF' ? 'application/pdf' : 'image/jpeg'
    }));

    const fileUrl = `${process.env.NEON_STORAGE_PUBLIC_URL}/${storageKey}`;

    const result = await pool.query(
      `INSERT INTO library_files (user_email, folder_id, name, file_type, file_size, file_url, storage_key, badge_text)
       VALUES ($1, $2, $3, $4, $5, $6, $7, $8)
       RETURNING id, user_email as "userEmail", name, file_type as "fileType", file_size as "fileSize", file_url as "fileUrl", badge_text as "badgeText"`,
      [userEmail, folderId || null, name, fileType, fileSize, fileUrl, storageKey, badgeText || null]
    );

    res.json(result.rows[0]);
  } catch (err) {
    res.status(500).json({ error: err.message });
  }
});

// Biblioteca: Excluir Arquivo
app.delete('/library/files/:id', async (req, res) => {
  const { id } = req.params;
  try {
    const fileResult = await pool.query('SELECT storage_key FROM library_files WHERE id = $1', [id]);
    if (fileResult.rows.length > 0 && fileResult.rows[0].storage_key) {
      await s3.send(new DeleteObjectCommand({
        Bucket: process.env.NEON_STORAGE_BUCKET,
        Key: fileResult.rows[0].storage_key
      }));
    }
    await pool.query('DELETE FROM library_files WHERE id = $1', [id]);
    res.json({ success: true });
  } catch (err) {
    res.status(500).json({ success: false, message: err.message });
  }
});

const PORT = process.env.PORT || 3000;
app.listen(PORT, () => console.log(`Otho Backend rodando na porta ${PORT}`));
```

---

## 4. Variáveis de Ambiente no Render

No painel do **Render** (`Environment Settings`), configure:

- `DATABASE_URL`: `postgres://user:password@ep-xyz.neon.tech/neondb?sslmode=require`
- `NEON_STORAGE_ENDPOINT`: `https://...` (Endpoint do Neon Object Storage)
- `NEON_STORAGE_KEY_ID`: Suas credenciais de acesso ao storage
- `NEON_STORAGE_SECRET_KEY`: Sua chave secreta do storage
- `NEON_STORAGE_BUCKET`: Nome do bucket (ex: `otho-library-assets`)
- `NEON_STORAGE_PUBLIC_URL`: URL pública ou CDN para arquivos do bucket
