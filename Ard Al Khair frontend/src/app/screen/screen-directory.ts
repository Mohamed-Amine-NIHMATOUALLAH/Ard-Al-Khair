import { farmScreens } from './farm-data';
import { irrigationScreens } from './irrigation-data';
import { monitorScreens } from './monitor-data';
import { otherScreens, weatherScreens } from './weather-data';
import { Injectable } from '@angular/core';
import { Screen } from './model';
const screens = {...farmScreens,...irrigationScreens,...monitorScreens,...otherScreens,...weatherScreens};
@Injectable({providedIn:'root'})
export class ScreenDirectory {
  get(slug:string):Screen { return screens[slug]; }
}
