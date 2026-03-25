import { Component } from '@angular/core';
import { RouterOutlet } from '@angular/router';
import { ToastStackComponent } from './shared/components/toast/toast-stack.component';

@Component({
  selector: 'bus-root',
  imports: [RouterOutlet, ToastStackComponent],
  templateUrl: './app.html',
  styleUrl: './app.scss'
})
export class App {
}
