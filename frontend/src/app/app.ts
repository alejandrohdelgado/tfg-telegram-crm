import { DatePipe } from '@angular/common';
import {
  Component,
  computed,
  ElementRef,
  inject,
  OnDestroy,
  OnInit,
  signal,
  viewChild,
} from '@angular/core';
import { AuthService } from './auth/auth.service';
import { DeliveryStatus, PanelMessage } from './conversation';
import { PanelStore } from './panel-store';

@Component({
  imports: [DatePipe],
  selector: 'app-root',
  styleUrl: './app.css',
  templateUrl: './app.html',
})
export class App implements OnInit, OnDestroy {
  protected readonly store = inject(PanelStore);
  protected readonly auth = inject(AuthService);
  protected readonly loginUsername = signal('');
  protected readonly loginPassword = signal('');
  protected readonly loginError = signal('');
  protected readonly draft = signal('');
  protected readonly sending = signal(false);
  protected readonly selectedFile = signal<File | null>(null);
  protected readonly selectedFileName = signal('');
  protected readonly fileInput =
    viewChild<ElementRef<HTMLInputElement>>('fileInput');
  protected readonly showConversation = signal(false);
  protected readonly messageList =
    viewChild<ElementRef<HTMLUListElement>>('messageList');
  private readonly lastTypingAt = new Map<string, number>();

  protected readonly unreadTotal = computed(() =>
    this.store.clients().reduce((total, client) => total + client.unreadCount, 0),
  );

  protected readonly businessLabel = computed(() => {
    const connections = this.store.connections();
    if (!connections.length) return 'Business sin conectar';
    return connections.some((connection) => connection.enabled)
      ? 'Business conectado'
      : 'Business inactivo';
  });

  ngOnInit(): void {
    if (this.auth.isAuthenticated()) {
      this.startPanel();
    }
  }

  private startPanel(): void {
    this.store.loadClients();
    this.store.loadConnections();
    this.store.connectEvents();
  }

  protected updateLoginUsername(event: Event): void {
    this.loginUsername.set((event.target as HTMLInputElement).value);
  }

  protected updateLoginPassword(event: Event): void {
    this.loginPassword.set((event.target as HTMLInputElement).value);
  }

  protected login(event: Event): void {
    event.preventDefault();
    this.loginError.set('');
    this.auth
      .login(this.loginUsername().trim(), this.loginPassword())
      .subscribe((ok) => {
        if (ok) {
          this.startPanel();
        } else {
          this.loginError.set('Usuario o contraseña incorrectos');
        }
      });
  }

  protected logout(): void {
    this.store.disconnectEvents();
    this.auth.logout();
  }

  ngOnDestroy(): void {
    this.store.disconnectEvents();
  }

  protected selectClient(clientId: string): void {
    this.store.selectClient(clientId);
    this.showConversation.set(true);
  }

  protected updateDraft(event: Event): void {
    this.draft.set((event.target as HTMLTextAreaElement).value);
    const clientId = this.store.selectedClientId();
    if (!clientId) return;
    const now = Date.now();
    const previous = this.lastTypingAt.get(clientId);
    if (previous !== undefined && now - previous < 4000) return;
    this.lastTypingAt.set(clientId, now);
    this.store.notifyTyping(clientId);
  }

  protected canSend(): boolean {
    if (this.selectedFile()) {
      return !this.sending() && this.store.selectedClient()?.canReply !== false;
    }
    const text = this.draft().trim();
    return (
      text.length > 0 &&
      text.length <= 4096 &&
      !this.sending() &&
      this.store.selectedClient()?.canReply !== false
    );
  }

  protected onFileSelected(event: Event): void {
    const input = event.target as HTMLInputElement;
    const file = input.files?.[0] ?? null;
    this.selectedFile.set(file);
    this.selectedFileName.set(file?.name ?? '');
  }

  protected clearFile(): void {
    this.selectedFile.set(null);
    this.selectedFileName.set('');
    const input = this.fileInput()?.nativeElement;
    if (input) input.value = '';
  }

  protected send(event: Event): void {
    event.preventDefault();
    if (this.sending()) return;
    const file = this.selectedFile();
    if (file) {
      this.sendFile(file);
      return;
    }
    const text = this.draft().trim();
    if (!text || text.length > 4096) return;
    this.sending.set(true);
    this.store.sendMessage(text).subscribe((sent) => {
      this.sending.set(false);
      if (sent) {
        this.draft.set('');
        this.scrollToBottom();
      }
    });
  }

  private sendFile(file: File): void {
    this.sending.set(true);
    this.store.sendMedia(file, this.draft()).subscribe((sent) => {
      this.sending.set(false);
      if (sent) {
        this.clearFile();
        this.draft.set('');
        this.scrollToBottom();
      }
    });
  }

  protected handleComposerKeydown(event: KeyboardEvent): void {
    if (event.key !== 'Enter' || event.shiftKey) return;
    event.preventDefault();
    this.send(event);
  }

  protected retry(message: PanelMessage): void {
    this.store.retryMessage(message);
  }

  protected reload(): void {
    this.store.loadClients();
  }

  protected initials(name: string): string {
    return name
      .split(/\s+/)
      .filter(Boolean)
      .slice(0, 2)
      .map((part) => part[0]?.toUpperCase() ?? '')
      .join('');
  }

  protected statusLabel(status: DeliveryStatus): string {
    const labels: Record<DeliveryStatus, string> = {
      PENDING: 'Pendiente',
      SENT: 'Enviado',
      DELIVERED: 'Entregado',
      FAILED: 'Fallido',
      READ: 'Leído',
    };
    return labels[status];
  }

  private scrollToBottom(): void {
    queueMicrotask(() => {
      const list = this.messageList()?.nativeElement;
      if (list) list.scrollTop = list.scrollHeight;
    });
  }
}
