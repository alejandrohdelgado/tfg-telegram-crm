import { PanelClient, PanelMessage } from './conversation';

export interface PanelState {
  clients: readonly PanelClient[];
  selectedClientId: string | null;
  messages: readonly PanelMessage[];
}

export function applySnapshot(
  state: PanelState,
  clients: readonly PanelClient[],
): PanelState {
  return { ...state, clients: [...clients] };
}

export function applyMessageCreated(
  state: PanelState,
  client: PanelClient,
  message: PanelMessage,
): PanelState {
  return {
    ...state,
    clients: upsertClient(state.clients, client),
    messages:
      state.selectedClientId === message.clientId
        ? upsertMessage(state.messages, message)
        : state.messages,
  };
}

export function applyMessageRead(
  state: PanelState,
  client: PanelClient,
  message: PanelMessage,
): PanelState {
  return {
    ...state,
    clients: upsertClient(state.clients, client),
    messages: state.messages.map((current) =>
      current.id === message.id ? message : current,
    ),
  };
}

export function applyDeliveryChanged(
  state: PanelState,
  client: PanelClient,
  message: PanelMessage,
): PanelState {
  return {
    ...state,
    clients: upsertClient(state.clients, client),
    messages: state.messages.map((current) =>
      current.id === message.id ? message : current,
    ),
  };
}

export function applyMessage(
  state: PanelState,
  message: PanelMessage,
): PanelState {
  return {
    ...state,
    messages:
      state.selectedClientId === message.clientId
        ? upsertMessage(state.messages, message)
        : state.messages,
  };
}

function upsertClient(
  clients: readonly PanelClient[],
  client: PanelClient,
): PanelClient[] {
  return sortClients([
    ...clients.filter((current) => current.id !== client.id),
    client,
  ]);
}

function upsertMessage(
  messages: readonly PanelMessage[],
  message: PanelMessage,
): PanelMessage[] {
  return [
    ...messages.filter((current) => current.id !== message.id),
    message,
  ].sort(compareMessages);
}

function sortClients(clients: readonly PanelClient[]): PanelClient[] {
  return [...clients].sort((a, b) => {
    if (a.lastMessageAt === b.lastMessageAt) return a.id.localeCompare(b.id);
    if (a.lastMessageAt === null) return 1;
    if (b.lastMessageAt === null) return -1;
    return b.lastMessageAt.localeCompare(a.lastMessageAt);
  });
}

function compareMessages(a: PanelMessage, b: PanelMessage): number {
  const byDate = a.createdAt.localeCompare(b.createdAt);
  return byDate !== 0 ? byDate : a.id.localeCompare(b.id);
}
