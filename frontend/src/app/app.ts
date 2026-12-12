import { Component } from '@angular/core';
import { RouterLink, RouterOutlet } from '@angular/router';

@Component({
  imports: [RouterLink, RouterOutlet],
  selector: 'app-root',
  template: `
    <header class="site-header">
      <div class="container site-bar">
        <a class="brand" routerLink="/repositories" aria-label="RepoPilot repository library">
          <span class="brand-mark" aria-hidden="true"><i></i></span>RepoPilot
        </a>
        <a class="project-link" href="https://github.com/AymanElh/RepoPilot" target="_blank" rel="noopener noreferrer">
          Project on GitHub <span aria-hidden="true">↗</span><span class="sr-only"> (opens in a new tab)</span>
        </a>
      </div>
    </header>
    <router-outlet />
  `,
})
export class App {}
