import { Component } from '@angular/core';
import { RouterOutlet } from '@angular/router';
import { RuntimePanelComponent, runtimePanelEnabled } from './runtime';
@Component({selector:'app-root',standalone:true,imports:[RouterOutlet,RuntimePanelComponent],
  template:'@if(preview){<app-runtime-panel/>}<router-outlet/>'})
export class AppComponent { readonly preview = runtimePanelEnabled; }
