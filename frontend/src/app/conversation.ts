export type MessageSender = 'client' | 'advisor';

export type DeliveryStatus = 'PENDING' | 'SENT' | 'DELIVERED' | 'FAILED' | 'READ';

export interface PanelClient {
  id: string;
  name: string;
  unreadCount: number;
  lastMessageAt: string | null;
}

export interface PanelMessage {
  id: string;
  clientId: string;
  text: string;
  sender: MessageSender;
  deliveryStatus: DeliveryStatus;
  readByAdvisor: boolean;
  createdAt: string;
}
