import { TestBed } from '@angular/core/testing';
import { provideRouter } from '@angular/router';
import { ChallengeCardComponent } from './challenge-card.component';
describe('ChallengeCardComponent', () => {
  it('escapes untrusted text and distinguishes missing reports from zero cost', async () => {
    await TestBed.configureTestingModule({
      imports: [ChallengeCardComponent],
      providers: [provideRouter([])],
    }).compileComponents();
    const fixture = TestBed.createComponent(ChallengeCardComponent);
    fixture.componentRef.setInput('challenge', {
      id: 1,
      title: '<img src=x onerror=alert(1)>',
      description: 'Soup',
      authorName: 'Cook',
      servings: 4,
      targetCostCentimes: 2000,
      cookMinutes: 30,
      trialCount: 0,
      averageRating: null,
      averageCostPerServingCentimes: null,
    });
    fixture.detectChanges();
    expect(fixture.nativeElement.querySelector('img')).toBeNull();
    expect(fixture.nativeElement.textContent).toContain('<img src=x onerror=alert(1)>');
    expect(fixture.nativeElement.textContent).toContain('—');
  });
});
