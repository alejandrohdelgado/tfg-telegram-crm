import { Component, inject, signal } from '@angular/core';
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

  protected toggleMenu(): void {
    this.menuOpen.update((isOpen) => !isOpen);
  }

  protected selectClient(clientId: string): void {
    this.conversationStore.selectConversation(clientId);
    this.menuOpen.set(false);
  }
}
