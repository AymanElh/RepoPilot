import { Component } from '@angular/core';

@Component({
  selector: 'app-index-illustration',
  template: `
    <div class="stack-diagram">
      <div class="layer layer-base"></div>
      <div class="layer layer-index"></div>
      <div class="layer layer-source"><span>&lt;/&gt;</span></div>
      <span class="callout source-callout">source</span>
      <span class="callout index-callout">index</span>
    </div>
  `,
  styleUrl: './index-illustration.css',
})
export class IndexIllustration {}
