import { Injectable, signal } from '@angular/core';

export type ToastTipo = 'success' | 'error' | 'info' | 'warning';

export interface ToastItem {
  id: number;
  mensagem: string;
  tipo: ToastTipo;
}

@Injectable({
  providedIn: 'root'
})
export class ToastService {
  readonly toasts = signal<ToastItem[]>([]);
  private nextId = 1;

  mostrar(mensagem: string, tipo: ToastTipo = 'info'): void {
    const id = this.nextId++;
    this.toasts.update(lista => [...lista, { id, mensagem, tipo }]);
    setTimeout(() => this.fechar(id), 4000);
  }

  fechar(id: number): void {
    this.toasts.update(lista => lista.filter(t => t.id !== id));
  }
}
