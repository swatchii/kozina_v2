import { TestBed } from '@angular/core/testing';
import { HttpClient, provideHttpClient, withInterceptors } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { Router } from '@angular/router';
import { of } from 'rxjs';
import { AuthService } from './auth.service';
import { authInterceptor } from './auth.interceptor';
describe('authInterceptor security', () => {
  let http: HttpTestingController;
  let client: HttpClient;
  const auth = { accessToken: () => 'secret', refresh: () => of({}), clear: vi.fn() };
  beforeEach(() => {
    auth.clear.mockClear();
    TestBed.configureTestingModule({
      providers: [
        provideHttpClient(withInterceptors([authInterceptor])),
        provideHttpClientTesting(),
        { provide: AuthService, useValue: auth },
        { provide: Router, useValue: { navigateByUrl: vi.fn() } },
      ],
    });
    http = TestBed.inject(HttpTestingController);
    client = TestBed.inject(HttpClient);
  });
  afterEach(() => http.verify());
  it('never leaks a JWT to external or protocol-relative URLs', () => {
    for (const url of [
      'https://evil.test/api/v1/challenges',
      '//evil.test/api/v1/challenges',
      '/recipes/image.jpg',
    ]) {
      client.get(url).subscribe();
      const req = http.expectOne(url);
      expect(req.request.headers.has('Authorization')).toBe(false);
      req.flush({});
    }
  });
  it('adds credentials only to internal API calls', () => {
    client.get('/api/v1/challenges').subscribe();
    const req = http.expectOne('/api/v1/challenges');
    expect(req.request.headers.get('Authorization')).toBe('Bearer secret');
    req.flush({});
    client.post('/api/v1/auth/login', {}).subscribe();
    const login = http.expectOne('/api/v1/auth/login');
    expect(login.request.headers.has('Authorization')).toBe(false);
    login.flush({});
  });
  it('keeps a refreshed session when the retried request is forbidden', () => {
    let errorStatus = 0;
    client.get('/api/v1/challenges').subscribe({ error: (e) => (errorStatus = e.status) });
    http.expectOne('/api/v1/challenges').flush({}, { status: 401, statusText: 'Unauthorized' });
    http.expectOne('/api/v1/challenges').flush({}, { status: 403, statusText: 'Forbidden' });
    expect(errorStatus).toBe(403);
    expect(auth.clear).not.toHaveBeenCalled();
  });
});
