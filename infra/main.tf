# Variables locales : utilise le workspace Terraform actif (ou la variable environnement par défaut)
locals {
  env     = terraform.workspace == "default" ? var.environnement : terraform.workspace
  prefixe = "${local.env}-ardalkhair"
}

# ---------- Réseau et stockage
resource "docker_network" "reseau" {
  name = "${local.prefixe}-net"
}

# ---------- Base de données et administration (module)
module "base_donnees" {
  source = "./modules/base_donnees"

  prefixe      = local.prefixe
  reseau       = docker_network.reseau.name
  mot_de_passe = var.db_password
  port_adminer = lookup(var.ports_adminer, local.env, 8080)
}

# ---------- Application Ard Al Khair (Frontend)
resource "docker_image" "frontend" {
  name         = "ard-al-khair-frontend:${var.version_app}"
  keep_locally = true

  build {
    context = "${path.module}/../Ard Al Khair frontend"
  }
}

resource "docker_container" "frontend" {
  name    = "${local.prefixe}-frontend"
  image   = docker_image.frontend.image_id
  restart = "unless-stopped"

  ports {
    internal = 8080
    external = 4200
  }

  networks_advanced {
    name = docker_network.reseau.name
  }

  depends_on = [module.base_donnees]
}
