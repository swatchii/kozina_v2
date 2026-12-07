import { TestBed } from '@angular/core/testing';
import { RecipePhotoComponent } from './recipe-photo.component';

describe('RecipePhotoComponent', () => {
  beforeEach(async () => {
    await TestBed.configureTestingModule({ imports: [RecipePhotoComponent] }).compileComponents();
  });

  it('renders the photo lazily with its alt text', () => {
    const fixture = TestBed.createComponent(RecipePhotoComponent);
    fixture.componentRef.setInput('src', '/recipes/harira.jpg');
    fixture.componentRef.setInput('alt', 'Photo de Harira');
    fixture.detectChanges();

    const img: HTMLImageElement | null = fixture.nativeElement.querySelector('img');
    expect(img).not.toBeNull();
    expect(img?.getAttribute('src')).toBe('/recipes/harira.jpg');
    expect(img?.getAttribute('alt')).toBe('Photo de Harira');
    expect(img?.getAttribute('loading')).toBe('lazy');
  });

  it('shows a neutral placeholder without a source or after a load error', () => {
    const fixture = TestBed.createComponent(RecipePhotoComponent);
    fixture.componentRef.setInput('alt', 'Photo de Harira');
    fixture.detectChanges();
    expect(fixture.nativeElement.querySelector('img')).toBeNull();
    expect(fixture.nativeElement.querySelector('svg')).not.toBeNull();

    fixture.componentRef.setInput('src', '/recipes/missing.jpg');
    fixture.detectChanges();
    fixture.nativeElement.querySelector('img').dispatchEvent(new Event('error'));
    fixture.detectChanges();
    expect(fixture.nativeElement.querySelector('img')).toBeNull();
  });
});
