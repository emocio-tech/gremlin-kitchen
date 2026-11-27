import { TestBed } from '@angular/core/testing';
import { GenerationNoticesComponent } from './generation-notices.component';

describe('GenerationNoticesComponent', () => {
  async function render(notices: readonly string[]): Promise<HTMLElement> {
    const fixture = TestBed.createComponent(GenerationNoticesComponent);
    fixture.componentRef.setInput('notices', notices);
    await fixture.whenStable();
    return fixture.nativeElement as HTMLElement;
  }

  function texts(root: HTMLElement): string[] {
    return Array.from(root.querySelectorAll('li')).map((item) => item.textContent ?? '');
  }

  it('should show a single notice', async () => {
    const root = await render(['Un avis.']);

    expect(texts(root).map((text) => text.trim())).toEqual(['Un avis.']);
  });

  it('should show several notices in the received order', async () => {
    const root = await render(['Second par ordre alphabétique.', 'Premier.', 'Troisième.']);

    expect(texts(root).map((text) => text.trim())).toEqual([
      'Second par ordre alphabétique.',
      'Premier.',
      'Troisième.',
    ]);
  });

  it('should show the text as received, without reformulation or markup interpretation', async () => {
    const received = "Ingrédient « lait de coco » ignoré <b>gras</b> & l'allergène « lactose ».";
    const root = await render([received]);

    expect(root.querySelector('li')?.textContent?.trim()).toBe(received);
    expect(root.querySelector('b')).toBeNull();
  });

  it('should show nothing when there is no notice', async () => {
    const root = await render([]);

    expect(root.querySelector('li')).toBeNull();
    expect(root.querySelector('ul')).toBeNull();
    expect((root.textContent ?? '').trim()).toBe('');
  });
});
