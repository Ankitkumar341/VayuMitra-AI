import { HttpClient, HttpParams } from '@angular/common/http';
import { Injectable, inject } from '@angular/core';
import { Observable } from 'rxjs';
import {
  AqiSnapshot,
  CleanRouteMode,
  CleanRouteResponse,
  GeneratedPlanResponse,
  GroundedPlanContext,
  HouseholdProfileRequest,
  PurifierSizeResponse,
} from '../models/vayumitra.models';

@Injectable({ providedIn: 'root' })
export class VayuMitraApiService {
  private readonly http = inject(HttpClient);

  getCityAqi(city: string): Observable<AqiSnapshot> {
    const params = new HttpParams().set('city', city);
    return this.http.get<AqiSnapshot>('/api/aqi', { params });
  }

  getAqiByCoords(lat: number, lon: number): Observable<AqiSnapshot> {
    const params = new HttpParams().set('lat', String(lat)).set('lon', String(lon));
    return this.http.get<AqiSnapshot>('/api/aqi/by-coords', { params });
  }

  groundPlan(profile: HouseholdProfileRequest): Observable<GroundedPlanContext> {
    return this.http.post<GroundedPlanContext>('/api/plans/ground', profile);
  }

  generatePlan(profile: HouseholdProfileRequest): Observable<GeneratedPlanResponse> {
    return this.http.post<GeneratedPlanResponse>('/api/generate-plan', profile);
  }

  calculatePurifierSize(
    roomAreaM2: number,
    budgetTier: HouseholdProfileRequest['budgetTier']
  ): Observable<PurifierSizeResponse> {
    return this.http.post<PurifierSizeResponse>('/api/tools/purifier-size', {
      roomAreaM2,
      budgetTier,
    });
  }

  recordVisitorHit(): Observable<{ totalVisitors: number }> {
    return this.http.post<{ totalVisitors: number }>('/api/visitors/hit', {});
  }

  signup(payload: { name: string; email: string; password: string }): Observable<{
    uid: string;
    email: string;
    name: string;
    emailVerified: boolean;
    verificationLink?: string;
    message: string;
  }> {
    return this.http.post<{
      uid: string;
      email: string;
      name: string;
      emailVerified: boolean;
      verificationLink?: string;
      message: string;
    }>('/api/auth/signup', payload);
  }

  getFirebaseConfig(): Observable<{ apiKey: string; projectId: string; authDomain: string }> {
    return this.http.get<{ apiKey: string; projectId: string; authDomain: string }>('/api/auth/firebase-config');
  }

  login(payload: { email?: string; password?: string; idToken?: string }): Observable<{
    uid: string;
    email: string;
    name: string;
    emailVerified: boolean;
    idToken: string;
    message: string;
  }> {
    return this.http.post<{
      uid: string;
      email: string;
      name: string;
      emailVerified: boolean;
      idToken: string;
      message: string;
    }>('/api/auth/login', payload);
  }

  resendVerification(email: string): Observable<{ verificationLink?: string; message: string }> {
    return this.http.post<{ verificationLink?: string; message: string }>('/api/auth/resend-verification', { email });
  }

  checkVerificationStatus(payload: { email: string; password?: string }): Observable<{
    email: string;
    emailVerified: boolean;
    message: string;
  }> {
    return this.http.post<{
      email: string;
      emailVerified: boolean;
      message: string;
    }>('/api/auth/verification-status', payload);
  }

  searchLocations(query: string): Observable<
    Array<{
      name: string;
      label: string;
      subDistrict: string;
      district: string;
      state: string;
      country: string;
      lat: number;
      lon: number;
    }>
  > {
    return this.http.get<
      Array<{
        name: string;
        label: string;
        subDistrict: string;
        district: string;
        state: string;
        country: string;
        lat: number;
        lon: number;
      }>
    >('/api/locations/search', { params: { q: query } });
  }

  findCleanestRoute(payload: {
    fromLat: number;
    fromLon: number;
    fromLabel: string;
    toLat: number;
    toLon: number;
    toLabel: string;
    mode: CleanRouteMode;
  }): Observable<CleanRouteResponse> {
    return this.http.post<CleanRouteResponse>('/api/routes/cleanest', payload);
  }
}
