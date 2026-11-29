import {
  AfterViewInit,
  ChangeDetectionStrategy,
  Component,
  ElementRef,
  Input,
  OnChanges,
  OnDestroy,
  ViewChild,
  ViewEncapsulation,
} from '@angular/core';
import * as L from 'leaflet';

import { CleanRouteOption } from '../../core/models/vayumitra.models';

@Component({
  selector: 'app-clean-route-map',
  standalone: true,
  template: `
    <div class="vm-cr-map-wrap">
      <div #routeMap class="vm-cr-map-canvas" role="region" aria-label="Cleanest breathing route comparison map"></div>
      <div class="vm-cr-map-legend" aria-hidden="true">
        <span><i class="line-fastest"></i> Fastest Route</span>
        <span><i class="line-cleanest"></i> Cleanest Route</span>
        @if (allRoutes.length > 2) {
          <span><i class="line-alt"></i> Alt Routes ({{ allRoutes.length - 2 }})</span>
        }
      </div>
      @if (livePm25 !== null && liveAqi !== null) {
        <div class="vm-cr-live-badge">
          <img src="/assets/auth/brand/leaf-mark.svg" alt="" width="20" height="20" />
          <div>
            <strong>Real-Time Data</strong>
            <span>PM2.5: {{ livePm25 }} µg/m³ | AQI: {{ liveAqi }}</span>
          </div>
        </div>
      }
    </div>
  `,
  styles: [
    `
      .vm-cr-map-wrap {
        position: relative;
        width: 100%;
        border-radius: 12px;
        overflow: hidden;
        border: 1px solid var(--vm-line);
      }
      .vm-cr-map-canvas {
        width: 100%;
        height: 230px;
        z-index: 1;
      }
      .vm-cr-map-legend {
        position: absolute;
        top: 10px;
        right: 10px;
        z-index: 400;
        background: rgba(251, 248, 239, 0.95);
        border: 1px solid #c9c5b8;
        border-radius: 8px;
        padding: 0.42rem 0.65rem;
        display: flex;
        flex-direction: column;
        gap: 0.25rem;
        font-size: 0.74rem;
        font-weight: 700;
        color: #1e2b24;
        box-shadow: 0 2px 6px rgba(30, 43, 36, 0.12);
        span {
          display: inline-flex;
          align-items: center;
          gap: 0.42rem;
        }
        .line-fastest {
          width: 22px;
          height: 0;
          border-top: 3px dashed #dc2626;
          display: inline-block;
        }
        .line-cleanest {
          width: 22px;
          height: 0;
          border-top: 3.5px solid #14532d;
          display: inline-block;
        }
        .line-alt {
          width: 22px;
          height: 0;
          border-top: 3px dashed #2563eb;
          display: inline-block;
        }
      }
      .vm-cr-live-badge {
        position: absolute;
        bottom: 12px;
        left: 12px;
        z-index: 400;
        background: rgba(251, 248, 239, 0.96);
        border: 1px solid #c9c5b8;
        border-radius: 10px;
        padding: 0.42rem 0.7rem;
        display: inline-flex;
        align-items: center;
        gap: 0.48rem;
        box-shadow: 0 2px 8px rgba(30, 43, 36, 0.14);
        strong {
          display: block;
          font-size: 0.75rem;
          color: #174c3a;
          line-height: 1.15;
        }
        span {
          font-size: 0.72rem;
          font-weight: 600;
          color: #3f4a44;
        }
      }
      @media (max-width: 640px) {
        .vm-cr-map-canvas {
          height: 230px;
        }
      }
    `,
  ],
  encapsulation: ViewEncapsulation.None,
  changeDetection: ChangeDetectionStrategy.OnPush,
})
export class CleanRouteMapComponent implements AfterViewInit, OnChanges, OnDestroy {
  @ViewChild('routeMap', { static: true }) private mapEl!: ElementRef<HTMLDivElement>;

  @Input() fromLat = 28.65;
  @Input() fromLon = 77.2;
  @Input() fromLabel = 'Origin';
  @Input() toLat = 28.63;
  @Input() toLon = 77.23;
  @Input() toLabel = 'Destination';
  @Input() fastestCoords: number[][] = [];
  @Input() cleanestCoords: number[][] = [];
  @Input() allRoutes: CleanRouteOption[] = [];
  @Input() fastestId = '';
  @Input() cleanestId = '';
  @Input() selectedRouteId: string | null = null;
  @Input() livePm25: number | null = null;
  @Input() liveAqi: number | null = null;

  private map: L.Map | null = null;
  private routeLayer: L.LayerGroup | null = null;
  private routeBounds: L.LatLngBounds | null = null;

  ngAfterViewInit(): void {
    this.map = L.map(this.mapEl.nativeElement, {
      center: [this.fromLat, this.fromLon],
      zoom: 12,
      zoomControl: true,
      attributionControl: true,
    });

    L.tileLayer('https://{s}.tile.openstreetmap.org/{z}/{x}/{y}.png', {
      maxZoom: 18,
      attribution: '&copy; OpenStreetMap',
    }).addTo(this.map);

    this.routeLayer = L.layerGroup().addTo(this.map);
    this.renderRoutes();
  }

  ngOnChanges(): void {
    if (this.map && this.routeLayer) {
      this.renderRoutes();
    }
  }

  ngOnDestroy(): void {
    this.map?.remove();
    this.map = null;
  }

  fitRouteBounds(): void {
    if (this.map && this.routeBounds && this.routeBounds.isValid()) {
      this.map.fitBounds(this.routeBounds, { padding: [36, 36], animate: true });
    }
  }

  private renderRoutes(): void {
    if (!this.map || !this.routeLayer) {
      return;
    }
    this.routeLayer.clearLayers();
    const bounds = L.latLngBounds([]);

    const activeId = this.selectedRouteId || this.cleanestId;
    const altPalette = ['#2563eb', '#d97706', '#7c3aed', '#0891b2'];
    let altColorIdx = 0;

    const drawRoute = (
      coords: number[][],
      color: string,
      weight: number,
      opacity: number,
      dashArray: string | undefined,
      tooltip: string,
      isSelected: boolean
    ): void => {
      if (coords.length < 2) {
        return;
      }
      const pts = coords.map((p) => L.latLng(p[0], p[1]));
      pts.forEach((p) => bounds.extend(p));
      const line = L.polyline(pts, {
        color,
        weight: isSelected ? weight + 2 : weight,
        opacity: isSelected ? 1 : opacity,
        dashArray: isSelected ? undefined : dashArray,
      })
        .bindTooltip(tooltip)
        .addTo(this.routeLayer!);
      if (isSelected) {
        line.bringToFront();
      }
    };

    if (this.allRoutes.length > 0) {
      for (const alt of this.allRoutes) {
        if (alt.id === this.fastestId || alt.id === this.cleanestId) {
          continue;
        }
        const c = altPalette[altColorIdx++ % altPalette.length];
        const isSel = activeId === alt.id;
        drawRoute(
          alt.coordinates,
          c,
          4,
          activeId ? 0.55 : 0.88,
          '6, 6',
          `${alt.label}: ${alt.durationMin} min · ${alt.distanceKm} km · ≈ ${alt.estimatedInhaledUg} µg`,
          isSel
        );
      }
    }

    if (this.fastestCoords.length >= 2) {
      const isSel = activeId === this.fastestId && this.fastestId !== this.cleanestId;
      drawRoute(
        this.fastestCoords,
        '#dc2626',
        4.5,
        activeId && !isSel ? 0.55 : 0.94,
        '8, 8',
        'Fastest Route (Higher Traffic Smog)',
        isSel
      );
    }

    if (this.cleanestCoords.length >= 2) {
      const isSel = activeId === this.cleanestId;
      drawRoute(
        this.cleanestCoords,
        '#14532d',
        5.5,
        activeId && !isSel ? 0.6 : 0.98,
        undefined,
        'Cleanest Breathing Route',
        isSel
      );
    }

    const startPt = L.latLng(this.fromLat, this.fromLon);
    const endPt = L.latLng(this.toLat, this.toLon);
    bounds.extend(startPt);
    bounds.extend(endPt);

    L.circleMarker(startPt, {
      radius: 8,
      color: '#ffffff',
      weight: 2.5,
      fillColor: '#174c3a',
      fillOpacity: 1,
    })
      .bindTooltip(`Start: ${this.fromLabel}`, { permanent: true, direction: 'top', offset: [0, -8] })
      .addTo(this.routeLayer);

    L.circleMarker(endPt, {
      radius: 8,
      color: '#ffffff',
      weight: 2.5,
      fillColor: '#b93425',
      fillOpacity: 1,
    })
      .bindTooltip(`To: ${this.toLabel}`, { permanent: true, direction: 'top', offset: [0, -8] })
      .addTo(this.routeLayer);

    this.routeBounds = bounds;
    if (bounds.isValid()) {
      this.map.fitBounds(bounds, { padding: [36, 36] });
    }
  }
}
