export interface Link { label: string; to: string }
export interface Field { label: string; options: string[] }
export interface Panel {
  title: string;
  kind: 'image' | 'table' | 'chart' | 'facts' | 'metrics' | 'calendar' | 'upload' | 'forecast' | 'forms' | 'farms' | 'distribution';
  wide?: boolean;
  asset?: string;
  headers?: string[];
  rows?: string[][];
  links?: Link[];
  values?: number[];
  series?: string[];
  variant?: string;
}
export interface Screen {
  banner?: string;
  fields?: string[];
  tabs?: string[];
  buttons?: string[];
  panels: Panel[];
}
export const img = (title: string, asset: string, links: Link[] = []): Panel => ({title, asset, links, kind: 'image'});
export const table = (title: string, headers: string[], rows: string[][], links: Link[] = []): Panel => ({title, headers, rows, links, kind: 'table'});
export const facts = (title: string, rows: string[][], links: Link[] = [], asset?: string): Panel => ({title, rows, links, asset, kind: 'facts'});
export const metrics = (rows: string[][]): Panel => ({title: '', rows, kind: 'metrics', wide: true});
export const chart = (title: string, values: number[], series = ['Humidité du sol'], variant?: string): Panel => ({title, values, series, variant, kind: 'chart'});
export const wide = (panel: Panel): Panel => ({...panel, wide: true});
export const link = (label: string, to: string): Link => ({label, to});

