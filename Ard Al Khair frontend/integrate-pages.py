#!/usr/bin/env python3
"""
Script d'intégration automatique des nouvelles pages irrigation
Remplace les sections @if (view() === '...') dans le HTML principal
"""

import re
from pathlib import Path

def read_file(path):
    return Path(path).read_text(encoding='utf-8')

def write_file(path, content):
    Path(path).write_text(content, encoding='utf-8')

def extract_section(content, start_marker):
    """Extrait une section entre @if (view() === 'XXX') et son @} de fermeture"""
    # Trouve le début de la section
    pattern = rf"@if \(view\(\) === '{start_marker}'\) {{(.+?)(?=@if \(view\(\)|  }} @else|$)"
    match = re.search(pattern, content, re.DOTALL)
    if match:
        return match.group(1).strip()
    return None

def main():
    base_dir = Path('src/app/pages/irrigation')
    
    # Lire le fichier principal
    main_html = base_dir / 'irrigation-live.component.html'
    content = read_file(main_html)
    
    # Lire les nouvelles pages (sans les balises @if externes)
    recommendation_new = read_file(base_dir / 'irrigation-live-new-recommendation.html')
    forecast_new = read_file(base_dir / 'irrigation-live-new-forecast.html')
    recalculation_new = read_file(base_dir / 'irrigation-live-new-recalculation.html')
    
    # Extraire le contenu entre <!-- PAGE X --> et la fin
    def extract_page_content(text):
        # Enlever les commentaires de début et la balise @if externe
        lines = text.split('\n')
        start_idx = 0
        for i, line in enumerate(lines):
            if '@if (view() ===' in line:
                start_idx = i + 1
                break
        
        # Enlever la dernière ligne (fermeture @if)
        end_idx = len(lines)
        for i in range(len(lines) - 1, -1, -1):
            if lines[i].strip() == '}':
                end_idx = i
                break
        
        return '\n'.join(lines[start_idx:end_idx])
    
    recommendation_content = extract_page_content(recommendation_new)
    forecast_content = extract_page_content(forecast_new)
    recalculation_content = extract_page_content(recalculation_new)
    
    print("✓ Fichiers lus")
    print(f"  - Recommendation: {len(recommendation_content)} caractères")
    print(f"  - Forecast: {len(forecast_content)} caractères")
    print(f"  - Recalculation: {len(recalculation_content)} caractères")
    
    # Sauvegarder l'original
    backup = str(main_html) + '.backup-integration'
    write_file(backup, content)
    print(f"\n✓ Backup créé: {backup}")
    
    # Remplacer les sections - méthode simple : découper par @if (view() === 
    # et reconstruire avec les nouvelles sections
    
    # On va garder le début (header + démo mode) et reconstruire avec les nouvelles pages
    parts = content.split("@if (demoMode()) {")
    if len(parts) != 2:
        print("❌ Structure inattendue du fichier")
        return
    
    header = parts[0]
    rest_after_demo_start = parts[1]
    
    # Trouver la fin du bloc demo (après history)
    # On va chercher le dernier @if (view() === 'history') et prendre ce qui suit
    last_history = rest_after_demo_start.rfind("@if (view() === 'history')")
    if last_history == -1:
        print("❌ Section history non trouvée")
        return
    
    # Trouver le } @else après toutes les pages de démo
    after_pages_match = re.search(r'  } @else {', rest_after_demo_start)
    if not after_pages_match:
        print("❌ } @else non trouvé après les pages")
        return
    
    end_demo_idx = after_pages_match.start()
    footer = rest_after_demo_start[end_demo_idx:]
    
    # Reconstruire avec les nouvelles pages
    new_content = f"""{header}@if (demoMode()) {{

{recommendation_content}

{recalculation_content}

{forecast_content}

    @if (view() === 'planning') {{
      <!-- PLANNING À REFONDRE - Version temporaire conservée -->
      <section class="page-header">
        <div class="page-header-content">
          <h1 class="page-title">Planification des irrigations</h1>
        </div>
      </section>
      <div class="content-card">
        <p>Page en cours de refonte...</p>
      </div>
    }}

    @if (view() === 'history') {{
      <!-- HISTORY À REFONDRE - Version temporaire conservée -->
      <section class="page-header">
        <div class="page-header-content">
          <h1 class="page-title">Historique des irrigations</h1>
        </div>
      </section>
      <div class="content-card">
        <p>Page en cours de refonte...</p>
      </div>
    }}

{footer}"""
    
    # Écrire le nouveau fichier
    write_file(main_html, new_content)
    print(f"\n✅ Intégration terminée!")
    print(f"  - Fichier modifié: {main_html}")
    print(f"  - Nouvelles lignes: {len(new_content.split(chr(10)))}")
    print(f"\n⚠️  Pages PLANNING et HISTORY ont des placeholders temporaires")
    print(f"   Elles doivent être refondues dans la prochaine étape")

if __name__ == '__main__':
    main()
