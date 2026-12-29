import { Component } from '@angular/core';
import { RouterOutlet } from '@angular/router';
import { AssistantWidgetComponent } from './assistant-widget.component';
import { RuntimePanelComponent, runtimePanelEnabled } from './runtime';
@Component({selector:'app-root',standalone:true,imports:[RouterOutlet,RuntimePanelComponent,AssistantWidgetComponent],
  template:'@if(preview){<app-runtime-panel/>}<router-outlet/><app-assistant-widget/>'})
export class AppComponent { readonly preview = runtimePanelEnabled; }
