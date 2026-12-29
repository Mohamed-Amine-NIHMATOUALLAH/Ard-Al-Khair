import { Directive, effect, inject, input, signal } from '@angular/core';
import { DiseaseApiService } from './disease-api.service';

@Directive({
  selector: 'img[ardDiseaseImage]',
  host: {'[attr.src]': 'source()', '[hidden]': '!source()'}
})
export class DiseaseImageDirective {
  readonly ardDiseaseImage = input.required<string>();
  readonly source = signal<string | null>(null);
  private readonly api = inject(DiseaseApiService);

  constructor() {
    effect(onCleanup => {
      const id = this.ardDiseaseImage();
      this.source.set(null);
      if (!id) return;
      let url: string | undefined;
      const request = this.api.image(id).subscribe({
        next: image => {
          url = URL.createObjectURL(image);
          this.source.set(url);
        },
        error: () => this.source.set(null)
      });
      onCleanup(() => {
        request.unsubscribe();
        if (url) URL.revokeObjectURL(url);
      });
    });
  }
}
