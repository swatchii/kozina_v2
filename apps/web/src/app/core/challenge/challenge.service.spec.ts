import { TestBed } from '@angular/core/testing';
import { provideHttpClient } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { ChallengeService } from './challenge.service';
describe('ChallengeService', () => {
  let http: HttpTestingController;
  let service: ChallengeService;
  beforeEach(() => {
    TestBed.configureTestingModule({
      providers: [provideHttpClient(), provideHttpClientTesting()],
    });
    http = TestBed.inject(HttpTestingController);
    service = TestBed.inject(ChallengeService);
  });
  afterEach(() => http.verify());
  it('uses one bounded request with encoded search/filter parameters', () => {
    service.list('lentils & herbs', 2000, 2).subscribe();
    const req = http.expectOne((r) => r.url === '/api/v1/challenges');
    expect(req.request.params.get('q')).toBe('lentils & herbs');
    expect(req.request.params.get('maxCostPerServingCentimes')).toBe('2000');
    expect(req.request.params.get('size')).toBe('12');
    expect(req.request.params.get('page')).toBe('2');
    req.flush({ content: [] });
  });
  it('cancels obsolete searches when unsubscribed', () => {
    const subscription = service.list('old').subscribe();
    const req = http.expectOne((r) => r.url === '/api/v1/challenges');
    subscription.unsubscribe();
    expect(req.cancelled).toBe(true);
  });
  it('updates a trial idempotently with PUT', () => {
    const input = { rating: 4, costCentimes: 3500, servings: 4, note: 'Good', videoUrl: null };
    service.saveTrial(7, input).subscribe();
    const req = http.expectOne('/api/v1/challenges/7/trial');
    expect(req.request.method).toBe('PUT');
    expect(req.request.body).toEqual(input);
    req.flush({});
  });
});
