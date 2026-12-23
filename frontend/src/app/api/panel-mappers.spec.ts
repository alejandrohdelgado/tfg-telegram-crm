import { describe, expect, it } from 'vitest';
import { toPanelClient, toPanelMessage } from './panel-mappers';

describe('toPanelClient', () => {
  it('maps the summary and keeps a null last message date', () => {
    const client = toPanelClient({
      id: 'client-1',
      name: 'Ana',
      telegramChatId: 42,
      unreadCount: 3,
      lastMessageAt: null,
      channel: 'BOT',
      canReply: true,
      origin: 'campana',
      contactPhone: '+34600123456',
    });

    expect(client).toEqual({
      id: 'client-1',
      name: 'Ana',
      unreadCount: 3,
      lastMessageAt: null,
      channel: 'BOT',
      canReply: true,
      origin: 'campana',
      contactPhone: '+34600123456',
    });
  });
});

describe('toPanelMessage', () => {
  it('maps a client message', () => {
    const message = toPanelMessage({
      id: 'message-1',
      clientId: 'client-1',
      sender: 'CLIENT',
      content: 'Hola',
      deliveryStatus: 'DELIVERED',
      readByAdvisor: false,
      readByClient: false,
      createdAt: '2026-12-16T10:00:00Z',
      sentAt: null,
      deliveredAt: '2026-12-16T10:00:01Z',
      readAt: null,
      deletedAt: null,
      media: {
        id: 'media-1',
        kind: 'PHOTO',
        fileName: 'foto.png',
        mimeType: 'image/png',
        sizeBytes: 10,
        url: '/api/v1/media/media-1',
      },
    });

    expect(message).toEqual({
      id: 'message-1',
      clientId: 'client-1',
      text: 'Hola',
      sender: 'client',
      deliveryStatus: 'DELIVERED',
      readByAdvisor: false,
      createdAt: '2026-12-16T10:00:00Z',
      deletedAt: null,
      media: {
        id: 'media-1',
        kind: 'PHOTO',
        fileName: 'foto.png',
        mimeType: 'image/png',
        sizeBytes: 10,
        url: '/api/v1/media/media-1',
      },
    });
  });

  it('maps an advisor message with a failed delivery', () => {
    const message = toPanelMessage({
      id: 'message-2',
      clientId: 'client-1',
      sender: 'ADVISOR',
      content: 'Respuesta',
      deliveryStatus: 'FAILED',
      readByAdvisor: false,
      readByClient: false,
      createdAt: '2026-12-16T10:01:00Z',
      sentAt: null,
      deliveredAt: null,
      readAt: null,
      deletedAt: '2026-12-16T10:05:00Z',
      media: null,
    });

    expect(message.sender).toBe('advisor');
    expect(message.deletedAt).toBe('2026-12-16T10:05:00Z');
    expect(message.deliveryStatus).toBe('FAILED');
  });
});
