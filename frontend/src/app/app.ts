import { Component, ElementRef, inject, signal, viewChild } from '@angular/core';
import { ConversationStore } from './conversation-store';

@Component({
  imports: [],
  selector: 'app-root',
  styleUrl: './app.css',
  templateUrl: './app.html',
})
export class App {
  protected readonly conversationStore = inject(ConversationStore);
  protected readonly menuOpen = signal(false);
  protected readonly messageDraft = signal('');
  protected readonly messageList = viewChild<ElementRef<HTMLUListElement>>('messageList');

  protected updateMessageDraft(event: Event): void {
    this.messageDraft.set((event.target as HTMLTextAreaElement).value);
  }

  protected sendMessage(event: Event): void {
    event.preventDefault();
    const text = this.messageDraft().trim();
    if (!text) return;

    this.conversationStore.sendAdvisorMessage(text);
    this.messageDraft.set('');

    queueMicrotask(() => {
      const messageList = this.messageList()?.nativeElement;
      if (!messageList) return;

      messageList.scrollTop = messageList.scrollHeight;
    });
  }

  protected handleComposerKeydown(event: KeyboardEvent): void {
    if (event.key !== 'Enter' || event.shiftKey) return;

    event.preventDefault();
    this.sendMessage(event);
  }

  protected toggleMenu(): void {
    this.menuOpen.update((isOpen) => !isOpen);
  }

  protected selectClient(clientId: string): void {
    this.conversationStore.selectConversation(clientId);
    this.menuOpen.set(false);
  }
}
