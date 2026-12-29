import { Injectable } from '@angular/core';
import type { DemoAnalysis } from './irrigation-demo.service';
import { LOCAL_IRRIGATION_SCENARIO } from './irrigation-agronomy-reference';
import { estimateIrrigationScenario, irrigationProfileFor, IrrigationEstimateInput } from './irrigation-estimation-calculator';

@Injectable({providedIn: 'root'})
export class IrrigationEstimationService {
  readonly scenario = LOCAL_IRRIGATION_SCENARIO;

  estimate(input: IrrigationEstimateInput, at = new Date()): DemoAnalysis {
    return estimateIrrigationScenario(input, at);
  }

  profileFor(crop: string) {
    return irrigationProfileFor(crop);
  }
}
