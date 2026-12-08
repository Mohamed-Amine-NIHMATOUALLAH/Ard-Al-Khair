# ARD AL KHAIR — Tests et validation

## Résultats de référence (campagne du 7 décembre 2026)
| Module | Tests Surefire | Échecs | Couverture lignes |
|---|---:|---:|---:|
| config-server | 8 | 0 | 87,10 % (54/62) |
| discovery-server | 4 | 0 | 93,10 % (27/29) |
| api-gateway | 17 | 0 | 95,18 % (79/83) |
| access-service | 73 | 0 | — |
| access-service (Failsafe) | 13 | — | requiert Docker |
| **Total** | **115** | **0** | — |

## Seuils minimaux non négociables
| Périmètre | Seuil lignes |
|---|---:|
| Access Service — Domaine | 90 % |
| Access Service — Application | 85 % |
| Access Service — Global | 80 % |

## Règles de test
- Ne pas supprimer de tests valides.
- Ne pas désactiver de tests pour obtenir un résultat vert.
- Ne pas réduire les seuils JaCoCo existants.
- Ne pas créer de tests artificiels uniquement pour augmenter un pourcentage.
- Les tests Failsafe (integration-tests) pour Access Service nécessitent Docker (Testcontainers).
- Conserver l'agent Mockito explicite dans les surefire/failsafe argLine.
- Access Service : utiliser `-P spring-cloud` pour tester avec Config Client et Eureka Client.

## Commandes Maven
```powershell
# Tests des trois modules Spring Cloud uniquement
$env:JAVA_HOME = "$env:USERPROFILE\.jdks\ms-21.0.11"
$env:Path = "$env:JAVA_HOME\bin;$env:Path"
Set-Location "C:\Users\Mohamd Amine\Desktop\Ard Al Khair\Ard Al Khair Backend"
.\mvnw.cmd -B -ntp -pl "services/config-server,services/discovery-server,services/api-gateway" -am clean verify

# Tests Access Service avec profil spring-cloud (requiert Docker)
.\mvnw.cmd -B -ntp -P spring-cloud -pl "services/access-service" -am clean verify
```

## Script de validation complet
`docs/validation/Validate-SpringCloudInfrastructure.ps1`
Paramètres : `-AccessToken`, `-ExpiredToken`, `-NonInteractive`, `-JavaHome`, `-MavenRepository`.
Produit un rapport `rapport.md` dans un répertoire horodaté.
Retourne exit code 0 (succès), 1 (échec), 2 (bloqué).

## Profils JaCoCo
- Config Server : rapport généré à la phase `test`.
- Discovery Server / API Gateway : rapport généré à la phase `verify`.
- Access Service : agent en mode `append=true` pour cumuler Surefire et Failsafe.
