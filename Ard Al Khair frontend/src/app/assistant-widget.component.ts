import { CommonModule } from '@angular/common';
import { Component, inject, signal } from '@angular/core';
import { FormsModule } from '@angular/forms';
import { SessionContext } from './session-context';

interface ChatMsg {
  role: 'user' | 'assistant';
  content: string;
  sources?: string[];
}

interface ConversationSummary {
  id: string;
  title: string;
  forwarded_to_advisor: number;
  updated_at: string;
}

interface DirectMessage {
  id: string;
  thread_id: string;
  sender_role: string;
  sender_name: string;
  recipient_role: string;
  subject: string;
  content: string;
  attachment_summary?: string;
  created_at: string;
}

@Component({
  selector: 'app-assistant-widget',
  standalone: true,
  imports: [CommonModule, FormsModule],
  template: `
    <button class="assistant-fab" type="button" (click)="toggle()" aria-label="Ouvrir l'assistant IA et la messagerie">
      <span>{{ open() ? '✕' : '💬' }}</span>
      <span class="fab-label">{{ open() ? 'Fermer' : 'Assistant IA' }}</span>
    </button>

    @if (open()) {
      <section class="assistant-drawer" role="dialog" aria-label="Assistant IA RAG et Messagerie">
        <header class="drawer-head">
          <div>
            <h3>Ard Al Khair · Assistant</h3>
            <small>Ollama local (llama3.2) · RAG PDF & Messagerie</small>
          </div>
          <div class="drawer-tabs">
            <button type="button" [class.active]="tab() === 'rag'" (click)="switchTab('rag')">Chatbot PDF</button>
            <button type="button" [class.active]="tab() === 'msg'" (click)="switchTab('msg')">Messages</button>
          </div>
        </header>

        @if (tab() === 'rag') {
          <div class="drawer-body">
            <div class="upload-bar">
              <select #cat>
                <option value="maladie">PDF Maladie</option>
                <option value="irrigation">PDF Irrigation</option>
                <option value="general">Général</option>
              </select>
              <label class="upload-btn">
                + Ajouter un PDF
                <input type="file" accept=".pdf,.txt" (change)="uploadPdf($event, cat.value)" hidden>
              </label>
              <button type="button" class="mini-btn" (click)="newConversation()">Nouveau</button>
            </div>
            @if (statusMsg()) {
              <p class="status-note">{{ statusMsg() }}</p>
            }

            @if (conversations().length > 0) {
              <div class="history-strip">
                @for (c of conversations().slice(0, 5); track c.id) {
                  <button type="button" class="history-chip" [class.active]="c.id === conversationId()" (click)="openConversation(c.id)">
                    {{ c.title }}
                  </button>
                }
              </div>
            }

            <div class="chat-feed">
              @if (messages().length === 0) {
                <p class="empty-hint">Importez un rapport PDF (maladie ou irrigation) puis posez votre question à l’assistant IA local.</p>
              }
              @for (m of messages(); track $index) {
                <div class="bubble" [class.user]="m.role === 'user'">
                  <div class="bubble-text">{{ m.content }}</div>
                  @if (m.sources?.length) {
                    <small class="sources">Sources : {{ m.sources!.join(', ') }}</small>
                  }
                </div>
              }
              @if (busy()) {
                <div class="bubble">Réflexion en cours avec Ollama…</div>
              }
            </div>

            <div class="drawer-foot">
              <input
                type="text"
                [(ngModel)]="promptText"
                placeholder="Posez une question sur vos PDF…"
                (keydown.enter)="sendPrompt()"
              />
              <button type="button" class="send-btn" [disabled]="busy() || !promptText.trim()" (click)="sendPrompt()">Envoyer</button>
            </div>
            @if (conversationId()) {
              <button type="button" class="forward-btn" (click)="forwardConversation()">
                ↗ Transférer cette conversation au conseiller
              </button>
            }
          </div>
        } @else {
          <div class="drawer-body">
            <div class="chat-feed">
              @if (directMessages().length === 0) {
                <p class="empty-hint">Aucun message échangé pour le moment. Envoyez un message au {{ isAdvisor ? 'agriculteur' : 'conseiller' }}.</p>
              }
              @for (dm of directMessages(); track dm.id) {
                <div class="bubble" [class.user]="dm.sender_role === currentRole">
                  <div class="dm-meta">
                    <strong>{{ dm.sender_name }}</strong> · {{ dm.subject }}
                  </div>
                  <div class="bubble-text">{{ dm.content }}</div>
                  @if (dm.attachment_summary) {
                    <small class="sources">{{ dm.attachment_summary }}</small>
                  }
                </div>
              }
            </div>
            <div class="drawer-foot">
              <input
                type="text"
                [(ngModel)]="directText"
                placeholder="Écrire un message…"
                (keydown.enter)="sendDirect()"
              />
              <button type="button" class="send-btn" [disabled]="busy() || !directText.trim()" (click)="sendDirect()">Envoyer</button>
            </div>
          </div>
        }
      </section>
    }
  `,
  styles: [`
    .assistant-fab {
      position: fixed;
      right: 20px;
      bottom: 20px;
      z-index: 1200;
      display: inline-flex;
      align-items: center;
      gap: 8px;
      padding: 12px 18px;
      border-radius: 999px;
      border: none;
      background: linear-gradient(135deg, #0d5c2b, #198b45);
      color: #fff;
      font-weight: 700;
      box-shadow: 0 12px 28px rgba(10, 56, 30, 0.35);
      cursor: pointer;
    }
    .assistant-drawer {
      position: fixed;
      right: 20px;
      bottom: 78px;
      z-index: 1200;
      width: min(410px, calc(100vw - 24px));
      height: min(580px, calc(100vh - 110px));
      background: #fff;
      border: 1px solid #cfe0d4;
      border-radius: 18px;
      box-shadow: 0 24px 60px rgba(8, 38, 24, 0.28);
      display: flex;
      flex-direction: column;
      overflow: hidden;
    }
    .drawer-head {
      padding: 14px 16px;
      background: linear-gradient(135deg, #093524, #146c37);
      color: #fff;
    }
    .drawer-head h3 { margin: 0; font-size: 16px; }
    .drawer-head small { opacity: .85; font-size: 12px; }
    .drawer-tabs { display: flex; gap: 8px; margin-top: 10px; }
    .drawer-tabs button {
      flex: 1;
      border: 1px solid rgba(255,255,255,.3);
      background: rgba(255,255,255,.12);
      color: #fff;
      border-radius: 8px;
      padding: 6px 10px;
      font-weight: 600;
      cursor: pointer;
    }
    .drawer-tabs button.active { background: #fff; color: #0b4a26; border-color: #fff; }
    .drawer-body { flex: 1; display: flex; flex-direction: column; padding: 12px; gap: 8px; overflow: hidden; }
    .upload-bar { display: flex; gap: 6px; align-items: center; }
    .upload-bar select, .mini-btn, .upload-btn {
      font-size: 12px;
      padding: 6px 8px;
      border-radius: 8px;
      border: 1px solid #c9dbce;
      background: #f6faf7;
      color: #153120;
      cursor: pointer;
    }
    .upload-btn { background: #eaf6ee; font-weight: 600; }
    .status-note { margin: 0; font-size: 12px; color: #0f6b35; font-weight: 600; }
    .history-strip { display: flex; gap: 6px; overflow-x: auto; padding-bottom: 2px; }
    .history-chip {
      white-space: nowrap;
      font-size: 11px;
      padding: 4px 8px;
      border-radius: 999px;
      border: 1px solid #d5e4d8;
      background: #fff;
      cursor: pointer;
    }
    .history-chip.active { background: #0f6b35; color: #fff; border-color: #0f6b35; }
    .chat-feed { flex: 1; overflow-y: auto; display: flex; flex-direction: column; gap: 8px; padding-right: 4px; }
    .empty-hint { font-size: 13px; color: #52685c; text-align: center; margin: 24px 12px; }
    .bubble {
      align-self: flex-start;
      max-width: 88%;
      background: #f1f7f3;
      color: #122b1e;
      padding: 9px 12px;
      border-radius: 12px;
      font-size: 13px;
      line-height: 1.45;
      white-space: pre-wrap;
    }
    .bubble.user { align-self: flex-end; background: #126219; color: #fff; }
    .sources { display: block; margin-top: 6px; font-size: 11px; opacity: .8; }
    .dm-meta { font-size: 11px; margin-bottom: 4px; opacity: .85; }
    .drawer-foot { display: flex; gap: 8px; }
    .drawer-foot input {
      flex: 1;
      border: 1px solid #c9dbce;
      border-radius: 10px;
      padding: 9px 12px;
      font-size: 13px;
    }
    .send-btn {
      border: none;
      border-radius: 10px;
      padding: 0 14px;
      background: #126219;
      color: #fff;
      font-weight: 600;
      cursor: pointer;
    }
    .send-btn:disabled { opacity: .5; cursor: not-allowed; }
    .forward-btn {
      border: 1px solid #b9d5c1;
      background: #f2f9f4;
      color: #0f5629;
      border-radius: 10px;
      padding: 7px 10px;
      font-size: 12px;
      font-weight: 600;
      cursor: pointer;
    }
  `],
})
export class AssistantWidgetComponent {
  private readonly session = inject(SessionContext);
  private readonly baseUrl = 'http://127.0.0.1:8020';

  open = signal(false);
  tab = signal<'rag' | 'msg'>('rag');
  busy = signal(false);
  statusMsg = signal('');
  conversationId = signal<string | null>(null);
  messages = signal<ChatMsg[]>([]);
  conversations = signal<ConversationSummary[]>([]);
  directMessages = signal<DirectMessage[]>([]);

  promptText = '';
  directText = '';

  get currentRole(): string {
    return this.session.roles()[0] || 'AGRICULTEUR';
  }
  get isAdvisor(): boolean {
    return this.currentRole === 'CONSEILLER_AGRICOLE';
  }

  toggle() {
    const next = !this.open();
    this.open.set(next);
    if (next) {
      this.loadConversations();
      this.loadDirectMessages();
    }
  }

  switchTab(t: 'rag' | 'msg') {
    this.tab.set(t);
    if (t === 'msg') this.loadDirectMessages();
  }

  newConversation() {
    this.conversationId.set(null);
    this.messages.set([]);
    this.statusMsg.set('Nouvelle conversation prête.');
  }

  async loadConversations() {
    try {
      const resp = await fetch(`${this.baseUrl}/api/rag/conversations`);
      if (resp.ok) this.conversations.set(await resp.json());
    } catch { /* service offline */ }
  }

  async openConversation(id: string) {
    try {
      const resp = await fetch(`${this.baseUrl}/api/rag/conversations/${id}`);
      if (resp.ok) {
        const data = await resp.json();
        this.conversationId.set(id);
        this.messages.set(data.messages || []);
      }
    } catch { /* ignore */ }
  }

  async uploadPdf(event: Event, category: string) {
    const input = event.target as HTMLInputElement;
    const file = input.files?.[0];
    if (!file) return;
    this.busy.set(true);
    this.statusMsg.set('Indexation du PDF en cours…');
    try {
      const form = new FormData();
      form.append('file', file);
      form.append('category', category);
      const resp = await fetch(`${this.baseUrl}/api/rag/documents`, { method: 'POST', body: form });
      if (resp.ok) {
        const data = await resp.json();
        this.statusMsg.set(`PDF indexé : ${data.filename} (${data.chunks} passages)`);
      } else {
        this.statusMsg.set('Erreur lors de l’indexation du PDF.');
      }
    } catch {
      this.statusMsg.set('Service RAG inaccessible (port 8020).');
    } finally {
      this.busy.set(false);
      input.value = '';
    }
  }

  async sendPrompt() {
    const text = this.promptText.trim();
    if (!text || this.busy()) return;
    this.promptText = '';
    this.messages.update(m => [...m, { role: 'user', content: text }]);
    this.busy.set(true);
    try {
      const resp = await fetch(`${this.baseUrl}/api/rag/chat`, {
        method: 'POST',
        headers: { 'Content-Type': 'application/json' },
        body: JSON.stringify({
          message: text,
          conversation_id: this.conversationId(),
          owner_email: this.currentRole,
        }),
      });
      if (resp.ok) {
        const data = await resp.json();
        this.conversationId.set(data.conversation_id);
        this.messages.update(m => [...m, { role: 'assistant', content: data.answer, sources: data.sources }]);
        this.loadConversations();
      } else {
        this.messages.update(m => [...m, { role: 'assistant', content: 'Erreur lors de la réponse de Ollama.' }]);
      }
    } catch {
      this.messages.update(m => [...m, { role: 'assistant', content: 'Service RAG local inaccessible.' }]);
    } finally {
      this.busy.set(false);
    }
  }

  async forwardConversation() {
    const id = this.conversationId();
    if (!id) return;
    try {
      const resp = await fetch(`${this.baseUrl}/api/rag/conversations/${id}/forward`, { method: 'POST' });
      if (resp.ok) {
        this.statusMsg.set('Conversation transférée au conseiller avec succès !');
        this.loadDirectMessages();
      }
    } catch {
      this.statusMsg.set('Impossible de transférer la conversation.');
    }
  }

  async loadDirectMessages() {
    try {
      const resp = await fetch(`${this.baseUrl}/api/messages`);
      if (resp.ok) this.directMessages.set(await resp.json());
    } catch { /* ignore */ }
  }

  async sendDirect() {
    const content = this.directText.trim();
    if (!content || this.busy()) return;
    this.directText = '';
    this.busy.set(true);
    try {
      const resp = await fetch(`${this.baseUrl}/api/messages`, {
        method: 'POST',
        headers: { 'Content-Type': 'application/json' },
        body: JSON.stringify({
          sender_role: this.currentRole,
          sender_name: this.isAdvisor ? 'Conseiller agricole' : 'Agriculteur',
          recipient_role: this.isAdvisor ? 'AGRICULTEUR' : 'CONSEILLER_AGRICOLE',
          subject: 'Message direct',
          content,
        }),
      });
      if (resp.ok) this.loadDirectMessages();
    } finally {
      this.busy.set(false);
    }
  }
}
