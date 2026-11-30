import { Directive, ElementRef, signal, viewChild } from '@angular/core';

@Directive()
export abstract class MapViewport {
  abstract readonly mapWidth:number;
  abstract readonly mapHeight:number;
  readonly selected=signal('');
  readonly frame=viewChild.required<ElementRef<HTMLElement>>('frame');
  readonly zoom=signal(1);
  readonly offset=signal({x:0,y:0});
  readonly hint=signal(false);
  private drag?:{x:number;y:number;origin:{x:number;y:number};moved:boolean};
  private dragged=false;
  choose(key:string){if(!this.dragged)this.selected.set(key);}
  reset(){this.zoom.set(1);this.offset.set({x:0,y:0});this.selected.set('');}
  resize(step:number){this.zoom.update(v=>Math.max(1,Math.min(4,v+step)));this.pan(0,0);}
  pan(x:number,y:number){
    const limit=(this.zoom()-1)/2,origin=this.offset();
    this.offset.set({x:Math.max(-this.mapWidth*limit,Math.min(this.mapWidth*limit,origin.x+x)),y:Math.max(-this.mapHeight*limit,Math.min(this.mapHeight*limit,origin.y+y))});
  }
  start(e:PointerEvent){this.dragged=false;this.drag={x:e.clientX,y:e.clientY,origin:this.offset(),moved:false};}
  move(e:PointerEvent){
    if(!this.drag||this.zoom()<=1)return;
    const dx=e.clientX-this.drag.x,dy=e.clientY-this.drag.y;
    if(Math.abs(dx)+Math.abs(dy)<4&&!this.drag.moved)return;
    this.drag.moved=true;this.dragged=true;
    const svg=e.currentTarget as SVGSVGElement;
    svg.setPointerCapture(e.pointerId);
    const r=svg.getBoundingClientRect();
    this.offset.set(this.drag.origin);this.pan(dx*this.mapWidth/r.width,dy*this.mapHeight/r.height);
  }
  end(){this.drag=undefined;}
  key(e:KeyboardEvent){
    const arrows:Record<string,[number,number]>={ArrowLeft:[32,0],ArrowRight:[-32,0],ArrowUp:[0,24],ArrowDown:[0,-24]};
    if(arrows[e.key]){e.preventDefault();this.pan(...arrows[e.key]);}
    if(e.key==='+'||e.key==='='){e.preventDefault();this.resize(.5);}
    if(e.key==='-'){e.preventDefault();this.resize(-.5);}
    if(e.key==='Home'){e.preventDefault();this.reset();}
    if(e.key==='Escape')this.selected.set('');
  }
  async fullscreen(){try{if(document.fullscreenElement)await document.exitFullscreen();else await this.frame().nativeElement.requestFullscreen();}catch{this.hint.set(true);}}
}
