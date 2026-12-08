import { LocalizePipe } from '../../localize.pipe';
import { Component,input } from '@angular/core';
@Component({imports:[LocalizePipe],selector:'app-crop-summary',standalone:true,template:`<article [attr.data-kind]="kind()"><img [src]="image()" alt=""><div><span>{{ (label()) | localize }}</span><strong>{{ (count()) | localize }} @if(kind()!=='active'){<small>{{ (count()>1?'parcelles':'parcelle') | localize }}</small>}</strong></div></article>`,styles:`
 :host{display:block;min-width:0}article{height:78px;border:1px solid #ebeae8;border-radius:13px;background:#fcfbfa;display:flex;align-items:center;padding:8px 12px;gap:18px;box-shadow:0 3px 6px #301d1010,0 1px 2px #301d101c}
 article[data-kind=active]{background:linear-gradient(105deg,#f5fced,#f0fbe9)}article[data-kind=grapes]{background:#faf8fc}article[data-kind=olive]{background:#fbfcf9}img{height:61px;max-width:72px;object-fit:contain}span{display:block}strong{display:block;margin-top:2px;font:700 24px/1 Calibri,sans-serif}article[data-kind=active] strong{font-size:29px}small{font:600 20px 'Arial Narrow',sans-serif}
 @media(min-width:1500px){:host(:nth-child(1)) article>img {transform:translate(0px,0px)}
:host(:nth-child(2)) article>img {transform:translate(3px,0px)}
:host(:nth-child(3)) article>img {transform:translate(1px,0px)}
:host(:nth-child(4)) article>img {transform:translate(1px,0px)}}
 `})
export class CropSummaryComponent{readonly kind=input.required<string>();readonly label=input.required<string>();readonly count=input.required<number>();readonly image=input.required<string>();}
