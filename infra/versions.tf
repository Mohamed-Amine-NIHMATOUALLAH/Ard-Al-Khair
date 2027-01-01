# Configuration des versions de Terraform et du provider Docker
terraform {
  required_version = ">= 1.6"

  required_providers {
    docker = {
      source  = "kreuzwerker/docker"
      version = "~> 3.0"
    }
  }
}

# Déclaration du provider Docker (pilote le démon Docker local)
provider "docker" {
  # Sous Windows, décommenter la ligne suivante si nécessaire :
  # host = "npipe:////./pipe/docker_engine"
}
