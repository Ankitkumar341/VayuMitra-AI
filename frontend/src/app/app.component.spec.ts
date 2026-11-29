import { provideHttpClient } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { provideAnimationsAsync } from '@angular/platform-browser/animations/async';
import { TestBed } from '@angular/core/testing';
import { MessageService } from 'primeng/api';
import { AppComponent } from './app.component';

describe('AppComponent (Page 1 Guest View)', () => {
  beforeEach(async () => {
    await TestBed.configureTestingModule({
      imports: [AppComponent],
      providers: [provideHttpClient(), provideHttpClientTesting(), provideAnimationsAsync(), MessageService],
    }).compileComponents();
  });

  it('should compute passive lung-load cigarette equivalents from PM2.5', () => {
    const fixture = TestBed.createComponent(AppComponent);
    const component = fixture.componentInstance;

    component.aqiSnapshot.set({
      city: 'Delhi',
      country: 'India',
      lat: 28.65,
      lon: 77.23,
      usAqi: 312,
      pm25: 184.8,
      pm10: 250,
      no2: 45,
      co: 900,
      severity: 'SEVERE',
      observedAt: '2026-11-28T02:00',
      windSpeedKmh: 2.1,
      humidityPercent: 85,
      hourlyForecast: [],
      source: 'Open-Meteo',
      disclaimer: 'Estimate',
    });

    expect(component.passiveLungLoad().now).toBe(8.4);
    expect(component.passiveLungLoad().after).toBe(2.1);
  });

  it('should fetch AQI by coordinates when using current location', async () => {
    const fixture = TestBed.createComponent(AppComponent);
    const component = fixture.componentInstance;
    const httpMock = TestBed.inject(HttpTestingController);

    spyOn(navigator.geolocation, 'getCurrentPosition').and.callFake((success) => {
      success({
        coords: { latitude: 26.85, longitude: 80.95 },
      } as GeolocationPosition);
    });

    component.useCurrentLocation();

    const req = httpMock.expectOne('/api/aqi/by-coords?lat=26.85&lon=80.95');
    expect(req.request.method).toBe('GET');
    req.flush({
      city: 'Current Location 26.85, 80.95',
      country: 'GPS',
      lat: 26.85,
      lon: 80.95,
      usAqi: 145,
      pm25: 53.0,
      pm10: 88.0,
      no2: 20.0,
      co: 400.0,
      severity: 'UNHEALTHY_SENSITIVE',
      observedAt: '2026-11-28T02:00',
      windSpeedKmh: 4.5,
      humidityPercent: 65,
      hourlyForecast: [],
      source: 'Open-Meteo',
      disclaimer: 'Estimate',
    });

    await fixture.whenStable();
    expect(component.cityControl.value).toBe('Current Location 26.85, 80.95');
    expect(component.aqiSnapshot()?.usAqi).toBe(145);
    httpMock.verify();
  });

  it('should support all 12 audio brief languages and clear caption on stop', () => {
    const fixture = TestBed.createComponent(AppComponent);
    const component = fixture.componentInstance;

    component.aqiSnapshot.set({
      city: 'Delhi',
      country: 'India',
      lat: 28.65,
      lon: 77.23,
      usAqi: 210,
      pm25: 130,
      pm10: 190,
      no2: 40,
      co: 800,
      severity: 'VERY_UNHEALTHY',
      observedAt: '2026-11-28T02:00',
      windSpeedKmh: 3.0,
      humidityPercent: 75,
      hourlyForecast: [],
      source: 'Open-Meteo',
      disclaimer: 'Estimate',
    });

    expect(component.audioLanguages.length).toBe(12);
    for (const lang of component.audioLanguages) {
      expect(component.buildAudioBriefText(lang.code)).toContain('Delhi');
    }

    component.audioSpeaking.set(true);
    component.activeCaption.set('Sample caption');
    component.stopAudioBrief();
    expect(component.audioSpeaking()).toBeFalse();
    expect(component.activeCaption()).toBeNull();
  });

  it('should expose VayuMitra brand, Sign Up / Login label, and real-time ruler pointer', () => {
    const fixture = TestBed.createComponent(AppComponent);
    const component = fixture.componentInstance;

    expect(component.t().brandName).toBe('VayuMitra AI');
    expect(component.t().authBtn).toBe('Sign Up / Login');
    expect(component.rulerPointerPercent()).toBeGreaterThanOrEqual(0);
    expect(component.rulerPointerPercent()).toBeLessThanOrEqual(100);
    expect(component.storySlides().length).toBe(4);
  });

  it('should require login before opening share popup and format template with user name', async () => {
    const fixture = TestBed.createComponent(AppComponent);
    const component = fixture.componentInstance;
    const httpMock = TestBed.inject(HttpTestingController);

    component.openShareModal();
    expect(component.showAuthModal()).toBeTrue();
    expect(component.showShareModal()).toBeFalse();

    component.authForm.patchValue({ name: 'Ankit', email: 'ankit@example.com', password: 'Password123' });
    const loginPromise = component.submitAuth();

    const req = httpMock.expectOne('/api/auth/login');
    expect(req.request.method).toBe('POST');
    req.flush({
      uid: 'uid-1',
      email: 'ankit@example.com',
      name: 'Ankit',
      emailVerified: true,
      idToken: 'tok-123',
      message: 'Login successful.',
    });

    await loginPromise;
    expect(component.loggedInUser()?.name).toBe('Ankit');
    expect(component.showShareModal()).toBeTrue();
    expect(component.formattedShareTemplate()).toContain('Ankit shared a live VayuMitra AI');
    httpMock.verify();
  });

  it('should open Cleanest Breathing Route, order routes sequentially, and allow selecting alternatives', async () => {
    const fixture = TestBed.createComponent(AppComponent);
    const component = fixture.componentInstance;
    const httpMock = TestBed.inject(HttpTestingController);

    component.openCleanRoute('TWO_WHEELER');
    expect(component.activeView()).toBe('CLEAN_ROUTE');

    const req = httpMock.expectOne('/api/routes/cleanest');
    expect(req.request.method).toBe('POST');
    req.flush({
      fromLabel: 'Delhi, India',
      fromLat: 28.65,
      fromLon: 77.2,
      toLabel: 'Noida, India',
      toLat: 28.53,
      toLon: 77.39,
      mode: 'TWO_WHEELER',
      liveAqi: 267,
      livePm25: 206.5,
      windSpeedKmh: 2.5,
      fastestRoute: {
        id: 'route-0',
        label: 'Primary Corridor',
        durationMin: 17,
        distanceKm: 17.0,
        avgPm25: 250.0,
        estimatedInhaledUg: 83.6,
        highTrafficPercent: 73,
        exposureNote: 'Higher exposure',
        coordinates: [
          [28.65, 77.2],
          [28.53, 77.39],
        ],
      },
      cleanestRoute: {
        id: 'route-1',
        label: 'Alternative Corridor',
        durationMin: 17,
        distanceKm: 17.0,
        avgPm25: 242.0,
        estimatedInhaledUg: 81.2,
        highTrafficPercent: 68,
        exposureNote: 'Lower traffic',
        coordinates: [
          [28.65, 77.2],
          [28.58, 77.3],
          [28.53, 77.39],
        ],
      },
      allRoutes: [
        {
          id: 'route-0',
          label: 'Primary Corridor',
          durationMin: 17,
          distanceKm: 17.0,
          avgPm25: 250.0,
          estimatedInhaledUg: 83.6,
          highTrafficPercent: 73,
          exposureNote: 'Higher exposure',
          coordinates: [
            [28.65, 77.2],
            [28.53, 77.39],
          ],
        },
        {
          id: 'route-2',
          label: 'Alternative Corridor',
          durationMin: 23,
          distanceKm: 18.9,
          avgPm25: 220.0,
          estimatedInhaledUg: 99.7,
          highTrafficPercent: 53,
          exposureNote: 'Calm corridor',
          coordinates: [
            [28.65, 77.2],
            [28.6, 77.25],
            [28.53, 77.39],
          ],
        },
        {
          id: 'route-1',
          label: 'Alternative Corridor',
          durationMin: 17,
          distanceKm: 17.0,
          avgPm25: 242.0,
          estimatedInhaledUg: 81.2,
          highTrafficPercent: 68,
          exposureNote: 'Lower traffic',
          coordinates: [
            [28.65, 77.2],
            [28.58, 77.3],
            [28.53, 77.39],
          ],
        },
      ],
      reductionPercent: 3,
      timeDeltaMin: 0,
      keyInsights: ['Cleanest route cuts PM2.5 inhalation by 3%.'],
    });

    await fixture.whenStable();
    const ordered = component.orderedCleanRoutes();
    expect(ordered.length).toBe(3);
    expect(ordered[0].displayBadge).toBe('Cleanest');
    expect(ordered[1].displayBadge).toBe('Fastest');
    expect(ordered[2].displayBadge).toBe('Alt Route 1');
    expect(component.selectedCleanRouteId()).toBe('route-1');

    component.selectCleanRoute('route-2');
    expect(component.selectedCleanRouteId()).toBe('route-2');
    httpMock.verify();
  });

  it('should open Plan Builder from home CTA and calculate benefit percentage', () => {
    const fixture = TestBed.createComponent(AppComponent);
    const component = fixture.componentInstance;

    component.openPlanBuilder();
    expect(component.activeView()).toBe('PLAN_BUILDER');
    expect(component.planBenefitPercent()).toBeGreaterThanOrEqual(35);
    expect(component.planBenefitPercent()).toBeLessThanOrEqual(92);
  });
});
