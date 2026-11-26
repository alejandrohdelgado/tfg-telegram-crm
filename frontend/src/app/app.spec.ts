import { TestBed } from '@angular/core/testing';
import { App } from './app';

describe('App', () => {
  beforeEach(async () => {
    await TestBed.configureTestingModule({
      imports: [App],
    })
      .compileComponents();
  });

  it('should create the app', () => {
    const fixture = TestBed.createComponent(App);
    const app = fixture.componentInstance;
    expect(app).toBeTruthy();
  });

  it('should render title', async () => {
    const fixture = TestBed.createComponent(App);
    await fixture.whenStable();
    const compiled = fixture.nativeElement as HTMLElement;
    expect(compiled.querySelector('h1')?.textContent).toContain('Panel de conversaciones');
  });

  it('opens and closes the client menu from the header button', () => {
    const fixture = TestBed.createComponent(App);
    fixture.detectChanges();
    const button = fixture.nativeElement.querySelector(
      '.menu-toggle',
    ) as HTMLButtonElement;
    expect(button).toBeTruthy();
    expect(fixture.nativeElement.querySelector('nav[aria-label="Lista de clientes"]')).toBeNull();
    button.click();
    fixture.detectChanges();
    expect(fixture.nativeElement.querySelector('nav[aria-label="Lista de clientes"]')).not.toBeNull();
    button.click();
    fixture.detectChanges();
    expect(fixture.nativeElement.querySelector('nav[aria-label="Lista de clientes"]')).toBeNull();
  });

  it('shows the selected client and its message history', () => {
    const fixture = TestBed.createComponent(App);
    fixture.detectChanges();
    const menuButton = fixture.nativeElement.querySelector(
      '.menu-toggle',
    ) as HTMLButtonElement;
    menuButton.click();
    fixture.detectChanges();

    const buttons = fixture.nativeElement.querySelectorAll(
      'button',
    ) as NodeListOf<HTMLButtonElement>;
    const clientButton = Array.from(buttons).find((button) =>
      button.textContent?.includes('Cliente de prueba 2'),
    );
    expect(clientButton).toBeDefined();
    clientButton?.click();
    fixture.detectChanges();

    expect(fixture.nativeElement.querySelector('h2')?.textContent).toContain('Cliente de prueba 2');
    expect(fixture.nativeElement.textContent).toContain('Quería consultar el estado de mi trámite.');
  });

  it('shows unread indicators and clears them after opening that conversation', () => {
    const fixture = TestBed.createComponent(App);
    fixture.detectChanges();
    const menuButton = fixture.nativeElement.querySelector(
      '.menu-toggle',
    ) as HTMLButtonElement;
    expect(menuButton.getAttribute('aria-label')).toContain('Hay mensajes sin leer');
    menuButton.click();
    fixture.detectChanges();

    const readClientButton = Array.from(
      fixture.nativeElement.querySelectorAll('.client-choice') as NodeListOf<HTMLButtonElement>,
    ).find((button) => button.textContent?.includes('Cliente de prueba 1'));
    expect(readClientButton?.getAttribute('aria-label')).toBe('Cliente de prueba 1');

    const clientButton = Array.from(
      fixture.nativeElement.querySelectorAll('.client-choice') as NodeListOf<HTMLButtonElement>,
    ).find((button) => button.textContent?.includes('Cliente de prueba 2'));
    expect(clientButton?.getAttribute('aria-label')).toContain('mensajes sin leer');
    clientButton?.click();
    fixture.detectChanges();
    expect(menuButton.getAttribute('aria-label')).not.toContain('Hay mensajes sin leer');
  });
});
