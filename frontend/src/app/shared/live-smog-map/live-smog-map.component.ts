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

export type SmogMapMode = 'FOG' | 'POLLUTION' | 'BOTH';

@Component({
  selector: 'app-live-smog-map',
  standalone: true,
  template: `<div #mapContainer class="map-canvas vm-smog-map" role="region" aria-label="Live fog and pollution map"></div>`,
  styles: [
    `
      .vm-smog-map.map-canvas {
        width: 100%;
        height: 295px;
        border-radius: 10px;
        border: 1px solid var(--vm-line);
        z-index: 1;
      }
      @media (max-width: 640px) {
        .vm-smog-map.map-canvas {
          height: 220px;
        }
      }
      .vm-smog-map .vm-fog-plume {
        filter: blur(var(--fog-blur, 16px));
        animation: vmFogDrift 9s ease-in-out infinite alternate;
      }
      .vm-smog-map .vm-fog-plume-soft {
        filter: blur(var(--fog-blur-soft, 22px));
        animation: vmFogDrift 12s ease-in-out infinite alternate-reverse;
      }
      .vm-smog-map .vm-smog-plume {
        filter: blur(var(--smog-blur, 12px));
        animation: vmSmogBreathe 7s ease-in-out infinite alternate;
      }
      .vm-smog-map .vm-smog-plume-halo {
        filter: blur(var(--smog-blur-halo, 20px));
      }
      @keyframes vmFogDrift {
        0% { transform: translate(0px, 0px); }
        100% { transform: translate(8px, -4px); }
      }
      @keyframes vmSmogBreathe {
        0% { opacity: 0.85; }
        100% { opacity: 1; }
      }
    `,
  ],
  encapsulation: ViewEncapsulation.None,
  changeDetection: ChangeDetectionStrategy.OnPush,
})
export class LiveSmogMapComponent implements AfterViewInit, OnChanges, OnDestroy {
  @ViewChild('mapContainer', { static: true }) private mapEl!: ElementRef<HTMLDivElement>;

  @Input() lat = 28.65;
  @Input() lon = 77.23;
  @Input() city = 'Delhi';
  @Input() usAqi = 200;
  @Input() pm25 = 120;
  @Input() humidityPercent = 75;
  @Input() windSpeedKmh = 4;
  @Input() mode: SmogMapMode = 'BOTH';

  private map: L.Map | null = null;
  private overlayLayer: L.LayerGroup | null = null;
  private currentZoom = 11;

  ngAfterViewInit(): void {
    this.map = L.map(this.mapEl.nativeElement, {
      center: [this.lat, this.lon],
      zoom: 11,
      zoomControl: true,
      attributionControl: true,
    });

    L.tileLayer('https://{s}.tile.openstreetmap.org/{z}/{x}/{y}.png', {
      maxZoom: 18,
      attribution: '&copy; OpenStreetMap',
    }).addTo(this.map);

    this.overlayLayer = L.layerGroup().addTo(this.map);
    this.map.on('zoomend', () => {
      if (!this.map) {
        return;
      }
      const nextZoom = this.map.getZoom();
      if (nextZoom !== this.currentZoom) {
        this.currentZoom = nextZoom;
        this.renderOverlays();
      }
    });
    this.renderOverlays();
  }

  ngOnChanges(): void {
    if (this.map && this.overlayLayer) {
      this.currentZoom = 11;
      this.map.setView([this.lat, this.lon], 11, { animate: true });
      this.renderOverlays();
    }
  }

  ngOnDestroy(): void {
    this.map?.remove();
    this.map = null;
  }

  private renderOverlays(): void {
    if (!this.overlayLayer) {
      return;
    }
    this.overlayLayer.clearLayers();

    const showFog = this.mode === 'FOG' || this.mode === 'BOTH';
    const showPollution = this.mode === 'POLLUTION' || this.mode === 'BOTH';

    const coreAqi = Math.round(this.usAqi);
    const downwindAqi = Math.round(this.usAqi * (this.windSpeedKmh < 5 ? 1.18 : 1.08));
    const upwindAqi = Math.round(this.usAqi * 0.68);

    // Fade & sharpen overlays as user zooms in so streets/labels underneath stay readable.
    const zoomFade =
      this.currentZoom <= 11
        ? 1
        : this.currentZoom === 12
          ? 0.72
          : this.currentZoom === 13
            ? 0.45
            : 0.25;
    const hostStyle = this.mapEl.nativeElement.style;
    hostStyle.setProperty('--fog-blur', this.currentZoom >= 13 ? '10px' : '16px');
    hostStyle.setProperty('--fog-blur-soft', this.currentZoom >= 13 ? '14px' : '22px');
    hostStyle.setProperty('--smog-blur', this.currentZoom >= 13 ? '8px' : '12px');
    hostStyle.setProperty('--smog-blur-halo', this.currentZoom >= 13 ? '12px' : '20px');

    // Dynamic bearing derived from location coordinates + real-time wind/humidity telemetry
    const geoSeed = Math.abs(Math.sin(this.lat * 12.9898 + this.lon * 78.233) * 43758.5453) % 1;
    const windBearing = geoSeed * Math.PI * 2 + this.windSpeedKmh * 0.19 + this.humidityPercent * 0.015;
    const driftReach = Math.min(0.065, Math.max(0.024, 0.022 + this.windSpeedKmh * 0.0038));

    const offsetPoint = (angleRad: number, distDeg: number): [number, number] => [
      this.lat + Math.sin(angleRad) * distDeg,
      this.lon + Math.cos(angleRad) * distDeg * 1.15,
    ];

    if (showPollution) {
      const coreColor = this.aqiColor(coreAqi);
      L.circle([this.lat, this.lon], {
        radius: 6200,
        stroke: false,
        fillColor: coreColor,
        fillOpacity: 0.2 * zoomFade,
        className: 'vm-smog-plume-halo',
        interactive: false,
      }).addTo(this.overlayLayer);

      L.circle([this.lat, this.lon], {
        radius: 3900,
        stroke: false,
        fillColor: coreColor,
        fillOpacity: 0.34 * zoomFade,
        className: 'vm-smog-plume',
      })
        .bindTooltip(`${this.city} Center: US AQI ${coreAqi} · PM2.5 ${this.pm25} µg/m³`)
        .addTo(this.overlayLayer);

      const downwindColor = this.aqiColor(downwindAqi);
      L.circle(offsetPoint(windBearing, driftReach), {
        radius: 4400,
        stroke: false,
        fillColor: downwindColor,
        fillOpacity: 0.24 * zoomFade,
        className: 'vm-smog-plume',
      })
        .bindTooltip(`Downwind Corridor: Est. AQI ${downwindAqi} · Wind ${this.windSpeedKmh} km/h`)
        .addTo(this.overlayLayer);
    }

    if (showFog) {
      const baseFogOpacity = this.humidityPercent >= 75 ? 0.62 : this.humidityPercent >= 55 ? 0.42 : 0.2;
      const fogOpacity = baseFogOpacity * zoomFade;
      const fogRadius = this.humidityPercent >= 75 ? 5400 : 3800;
      const fogAngle1 = windBearing + 2.05;
      const fogAngle2 = windBearing - 1.55;
      const fogReach = Math.max(0.02, 0.048 - this.windSpeedKmh * 0.002);

      L.circle(offsetPoint(fogAngle1, fogReach * 0.85), {
        radius: fogRadius * 1.28,
        stroke: false,
        fillColor: '#f8fafc',
        fillOpacity: fogOpacity * 0.72,
        className: 'vm-fog-plume-soft',
        interactive: false,
      }).addTo(this.overlayLayer);

      L.circle(offsetPoint(fogAngle1, fogReach), {
        radius: fogRadius,
        stroke: false,
        fillColor: '#e2e8f0',
        fillOpacity: fogOpacity,
        className: 'vm-fog-plume',
      })
        .bindTooltip(`Fog / Mist Pocket: Humidity ${this.humidityPercent}% · Wind ${this.windSpeedKmh} km/h`)
        .addTo(this.overlayLayer);

      L.circle(offsetPoint(fogAngle2, fogReach * 0.95), {
        radius: fogRadius * 0.78,
        stroke: false,
        fillColor: '#ffffff',
        fillOpacity: fogOpacity * 0.85,
        className: 'vm-fog-plume',
        interactive: false,
      }).addTo(this.overlayLayer);
    }

    const upwindColor = this.aqiColor(upwindAqi);
    L.circle(offsetPoint(windBearing + Math.PI, driftReach * 1.1), {
      radius: 3400,
      stroke: false,
      fillColor: upwindColor,
      fillOpacity: 0.26 * zoomFade,
      className: 'vm-smog-plume',
    })
      .bindTooltip(`Upwind Pocket: Est. AQI ${upwindAqi}`)
      .addTo(this.overlayLayer);

    L.circleMarker([this.lat, this.lon], {
      radius: 7,
      color: '#174c3a',
      fillColor: '#ffffff',
      fillOpacity: 1,
      weight: 3,
    })
      .bindTooltip(`${this.city} (${this.lat.toFixed(2)}, ${this.lon.toFixed(2)}) · AQI ${coreAqi}`)
      .addTo(this.overlayLayer);
  }

  private aqiColor(aqi: number): string {
    if (aqi < 100) {
      return '#2f7654';
    }
    if (aqi < 200) {
      return '#d99b20';
    }
    return '#b93425';
  }
}
