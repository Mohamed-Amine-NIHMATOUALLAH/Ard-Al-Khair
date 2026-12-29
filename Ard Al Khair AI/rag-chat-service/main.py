from __future__ import annotations

import io
import json
import math
import os
import sqlite3
import uuid
from datetime import datetime, timezone
from pathlib import Path
from typing import Any

import httpx
from fastapi import FastAPI, File, Form, HTTPException, UploadFile
from fastapi.middleware.cors import CORSMiddleware
from pydantic import BaseModel

try:
    from pypdf import PdfReader
except Exception:
    PdfReader = None

OLLAMA_BASE_URL = os.getenv("OLLAMA_BASE_URL", "http://127.0.0.1:11434")
CHAT_MODEL = os.getenv("OLLAMA_CHAT_MODEL", "llama3.2:latest")
EMBED_MODEL = os.getenv("OLLAMA_EMBED_MODEL", "embeddinggemma:latest")
DB_PATH = Path(__file__).parent / "rag_chat.db"

app = FastAPI(title="Ard Al Khair RAG & Messaging Service", version="1.0.0")
app.add_middleware(
    CORSMiddleware,
    allow_origins=["*"],
    allow_credentials=True,
    allow_methods=["*"],
    allow_headers=["*"],
)


def now_iso() -> str:
    return datetime.now(timezone.utc).isoformat()


def get_db() -> sqlite3.Connection:
    conn = sqlite3.connect(DB_PATH)
    conn.row_factory = sqlite3.Row
    return conn


def init_db() -> None:
    with get_db() as conn:
        conn.executescript(
            """
            CREATE TABLE IF NOT EXISTS documents (
                id TEXT PRIMARY KEY,
                filename TEXT NOT NULL,
                category TEXT NOT NULL DEFAULT 'general',
                char_count INTEGER NOT NULL DEFAULT 0,
                created_at TEXT NOT NULL
            );
            CREATE TABLE IF NOT EXISTS chunks (
                id TEXT PRIMARY KEY,
                document_id TEXT NOT NULL,
                content TEXT NOT NULL,
                embedding TEXT,
                FOREIGN KEY (document_id) REFERENCES documents(id) ON DELETE CASCADE
            );
            CREATE TABLE IF NOT EXISTS conversations (
                id TEXT PRIMARY KEY,
                title TEXT NOT NULL,
                owner_email TEXT NOT NULL DEFAULT 'agriculteur',
                forwarded_to_advisor INTEGER NOT NULL DEFAULT 0,
                created_at TEXT NOT NULL,
                updated_at TEXT NOT NULL
            );
            CREATE TABLE IF NOT EXISTS chat_messages (
                id TEXT PRIMARY KEY,
                conversation_id TEXT NOT NULL,
                role TEXT NOT NULL,
                content TEXT NOT NULL,
                sources TEXT,
                created_at TEXT NOT NULL,
                FOREIGN KEY (conversation_id) REFERENCES conversations(id) ON DELETE CASCADE
            );
            CREATE TABLE IF NOT EXISTS direct_messages (
                id TEXT PRIMARY KEY,
                thread_id TEXT NOT NULL,
                sender_role TEXT NOT NULL,
                sender_name TEXT NOT NULL,
                recipient_role TEXT NOT NULL,
                subject TEXT,
                content TEXT NOT NULL,
                attachment_summary TEXT,
                created_at TEXT NOT NULL
            );
            """
        )


init_db()


def chunk_text(text: str, size: int = 800, overlap: int = 120) -> list[str]:
    clean = " ".join(text.split())
    if not clean:
        return []
    chunks = []
    start = 0
    while start < len(clean):
        end = start + size
        chunks.append(clean[start:end])
        if end >= len(clean):
            break
        start = max(0, end - overlap)
    return chunks


def extract_text(filename: str, data: bytes) -> str:
    if filename.lower().endswith(".pdf") and PdfReader is not None:
        reader = PdfReader(io.BytesIO(data))
        return "\n".join((page.extract_text() or "") for page in reader.pages)
    return data.decode("utf-8", errors="ignore")


async def ollama_embed(text: str) -> list[float] | None:
    try:
        async with httpx.AsyncClient(timeout=20.0) as client:
            resp = await client.post(
                f"{OLLAMA_BASE_URL}/api/embeddings",
                json={"model": EMBED_MODEL, "prompt": text[:1500]},
            )
            if resp.status_code == 200:
                vec = resp.json().get("embedding")
                if isinstance(vec, list) and vec:
                    return vec
    except Exception:
        return None
    return None


def cosine_sim(a: list[float], b: list[float]) -> float:
    dot = sum(x * y for x, y in zip(a, b))
    na = math.sqrt(sum(x * x for x in a))
    nb = math.sqrt(sum(y * y for y in b))
    if na == 0 or nb == 0:
        return 0.0
    return dot / (na * nb)


async def retrieve_chunks(query: str, top_k: int = 4) -> list[dict[str, Any]]:
    q_vec = await ollama_embed(query)
    q_words = set(w.lower() for w in query.split() if len(w) > 2)
    with get_db() as conn:
        rows = conn.execute(
            """
            SELECT c.content, c.embedding, d.filename, d.category
            FROM chunks c
            JOIN documents d ON d.id = c.document_id
            """
        ).fetchall()

    scored = []
    for row in rows:
        score = 0.0
        emb_raw = row["embedding"]
        if q_vec and emb_raw:
            try:
                score = cosine_sim(q_vec, json.loads(emb_raw))
            except Exception:
                score = 0.0
        else:
            content_low = row["content"].lower()
            score = sum(1.0 for w in q_words if w in content_low)
        scored.append(
            {
                "score": score,
                "filename": row["filename"],
                "category": row["category"],
                "content": row["content"],
            }
        )
    scored.sort(key=lambda x: x["score"], reverse=True)
    return scored[:top_k]


class ChatRequest(BaseModel):
    message: str
    conversation_id: str | None = None
    owner_email: str = "agriculteur"


class DirectMessageRequest(BaseModel):
    thread_id: str | None = None
    sender_role: str
    sender_name: str
    recipient_role: str
    subject: str | None = None
    content: str
    attachment_summary: str | None = None


@app.get("/health")
async def health() -> dict[str, Any]:
    return {
        "status": "UP",
        "ollama_url": OLLAMA_BASE_URL,
        "chat_model": CHAT_MODEL,
        "embed_model": EMBED_MODEL,
        "pypdf": PdfReader is not None,
    }


@app.get("/api/rag/documents")
async def list_documents() -> list[dict[str, Any]]:
    with get_db() as conn:
        rows = conn.execute(
            "SELECT id, filename, category, char_count, created_at FROM documents ORDER BY created_at DESC"
        ).fetchall()
    return [dict(r) for r in rows]


@app.post("/api/rag/documents")
async def upload_document(
    file: UploadFile = File(...),
    category: str = Form("general"),
) -> dict[str, Any]:
    data = await file.read()
    text = extract_text(file.filename or "document.pdf", data)
    if not text.strip():
        raise HTTPException(status_code=400, detail="Impossible d'extraire du texte depuis ce fichier.")

    doc_id = str(uuid.uuid4())
    parts = chunk_text(text)
    ts = now_iso()
    with get_db() as conn:
        conn.execute(
            "INSERT INTO documents (id, filename, category, char_count, created_at) VALUES (?, ?, ?, ?, ?)",
            (doc_id, file.filename or "document.pdf", category, len(text), ts),
        )
        for part in parts:
            emb = await ollama_embed(part)
            conn.execute(
                "INSERT INTO chunks (id, document_id, content, embedding) VALUES (?, ?, ?, ?)",
                (str(uuid.uuid4()), doc_id, part, json.dumps(emb) if emb else None),
            )
    return {
        "id": doc_id,
        "filename": file.filename,
        "category": category,
        "chunks": len(parts),
        "char_count": len(text),
    }


@app.get("/api/rag/conversations")
async def list_conversations() -> list[dict[str, Any]]:
    with get_db() as conn:
        rows = conn.execute(
            "SELECT id, title, owner_email, forwarded_to_advisor, created_at, updated_at FROM conversations ORDER BY updated_at DESC"
        ).fetchall()
    return [dict(r) for r in rows]


@app.get("/api/rag/conversations/{conversation_id}")
async def get_conversation(conversation_id: str) -> dict[str, Any]:
    with get_db() as conn:
        conv = conn.execute("SELECT * FROM conversations WHERE id = ?", (conversation_id,)).fetchone()
        if not conv:
            raise HTTPException(status_code=404, detail="Conversation introuvable")
        msgs = conn.execute(
            "SELECT id, role, content, sources, created_at FROM chat_messages WHERE conversation_id = ? ORDER BY created_at ASC",
            (conversation_id,),
        ).fetchall()
    return {
        "conversation": dict(conv),
        "messages": [
            {
                **dict(m),
                "sources": json.loads(m["sources"]) if m["sources"] else [],
            }
            for m in msgs
        ],
    }


@app.post("/api/rag/chat")
async def rag_chat(req: ChatRequest) -> dict[str, Any]:
    conv_id = req.conversation_id or str(uuid.uuid4())
    ts = now_iso()
    with get_db() as conn:
        existing = conn.execute("SELECT id FROM conversations WHERE id = ?", (conv_id,)).fetchone()
        if not existing:
            title = req.message.strip()[:60] or "Nouvelle conversation"
            conn.execute(
                "INSERT INTO conversations (id, title, owner_email, forwarded_to_advisor, created_at, updated_at) VALUES (?, ?, ?, 0, ?, ?)",
                (conv_id, title, req.owner_email, ts, ts),
            )
        conn.execute(
            "INSERT INTO chat_messages (id, conversation_id, role, content, sources, created_at) VALUES (?, ?, 'user', ?, NULL, ?)",
            (str(uuid.uuid4()), conv_id, req.message, ts),
        )

    top_chunks = await retrieve_chunks(req.message, top_k=4)
    context_blocks = [
        f"[{c['filename']} - {c['category']}]\n{c['content']}" for c in top_chunks if c["content"].strip()
    ]
    context_text = "\n\n".join(context_blocks)
    sources = list(dict.fromkeys(c["filename"] for c in top_chunks))

    system_prompt = (
        "Tu es l'assistant agricole intelligent d'Ard Al Khair. "
        "Réponds en français clair, structuré et pratique. "
        "Appuie-toi prioritairement sur les extraits de documents PDF fournis ci-dessous (rapports de maladie ou d'irrigation). "
        "Si le contexte est insuffisant, précise-le calmement et propose de consulter le conseiller agricole."
    )
    user_prompt = (
        f"Contexte extrait des PDF :\n{context_text}\n\nQuestion de l'utilisateur :\n{req.message}"
        if context_text
        else req.message
    )

    answer = "Le modèle local Ollama n'est pas joignable pour le moment."
    try:
        async with httpx.AsyncClient(timeout=120.0) as client:
            resp = await client.post(
                f"{OLLAMA_BASE_URL}/api/chat",
                json={
                    "model": CHAT_MODEL,
                    "stream": False,
                    "messages": [
                        {"role": "system", "content": system_prompt},
                        {"role": "user", "content": user_prompt},
                    ],
                },
            )
            if resp.status_code == 200:
                answer = resp.json().get("message", {}).get("content", answer)
            else:
                answer = f"Erreur Ollama ({resp.status_code}) : {resp.text[:200]}"
    except Exception as exc:
        answer = f"Impossible de contacter Ollama ({exc})."

    ts2 = now_iso()
    with get_db() as conn:
        conn.execute(
            "INSERT INTO chat_messages (id, conversation_id, role, content, sources, created_at) VALUES (?, ?, 'assistant', ?, ?, ?)",
            (str(uuid.uuid4()), conv_id, answer, json.dumps(sources), ts2),
        )
        conn.execute("UPDATE conversations SET updated_at = ? WHERE id = ?", (ts2, conv_id))

    return {
        "conversation_id": conv_id,
        "answer": answer,
        "sources": sources,
    }


@app.post("/api/rag/conversations/{conversation_id}/forward")
async def forward_to_advisor(conversation_id: str) -> dict[str, Any]:
    with get_db() as conn:
        conv = conn.execute("SELECT * FROM conversations WHERE id = ?", (conversation_id,)).fetchone()
        if not conv:
            raise HTTPException(status_code=404, detail="Conversation introuvable")
        msgs = conn.execute(
            "SELECT role, content FROM chat_messages WHERE conversation_id = ? ORDER BY created_at ASC",
            (conversation_id,),
        ).fetchall()
        summary = "\n".join(f"{'Agriculteur' if m['role']=='user' else 'Assistant IA'}: {m['content'][:220]}" for m in msgs[-6:])
        conn.execute("UPDATE conversations SET forwarded_to_advisor = 1 WHERE id = ?", (conversation_id,))
        msg_id = str(uuid.uuid4())
        conn.execute(
            """
            INSERT INTO direct_messages (id, thread_id, sender_role, sender_name, recipient_role, subject, content, attachment_summary, created_at)
            VALUES (?, ?, 'AGRICULTEUR', ?, 'CONSEILLER_AGRICOLE', ?, ?, ?, ?)
            """,
            (
                msg_id,
                conversation_id,
                conv["owner_email"],
                f"Transfert Chatbot : {conv['title']}",
                "Bonjour, je vous transmets cette conversation avec l'assistant IA pour avoir votre avis d'expert.",
                summary,
                now_iso(),
            ),
        )
    return {"status": "forwarded", "message_id": msg_id, "thread_id": conversation_id}


@app.get("/api/messages")
async def list_direct_messages(thread_id: str | None = None) -> list[dict[str, Any]]:
    with get_db() as conn:
        if thread_id:
            rows = conn.execute(
                "SELECT * FROM direct_messages WHERE thread_id = ? ORDER BY created_at ASC",
                (thread_id,),
            ).fetchall()
        else:
            rows = conn.execute(
                "SELECT * FROM direct_messages ORDER BY created_at DESC LIMIT 100"
            ).fetchall()
    return [dict(r) for r in rows]


@app.post("/api/messages")
async def send_direct_message(req: DirectMessageRequest) -> dict[str, Any]:
    msg_id = str(uuid.uuid4())
    thread_id = req.thread_id or str(uuid.uuid4())
    ts = now_iso()
    with get_db() as conn:
        conn.execute(
            """
            INSERT INTO direct_messages (id, thread_id, sender_role, sender_name, recipient_role, subject, content, attachment_summary, created_at)
            VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?)
            """,
            (
                msg_id,
                thread_id,
                req.sender_role,
                req.sender_name,
                req.recipient_role,
                req.subject or "Échange agricole",
                req.content,
                req.attachment_summary,
                ts,
            ),
        )
    return {
        "id": msg_id,
        "thread_id": thread_id,
        "created_at": ts,
    }
