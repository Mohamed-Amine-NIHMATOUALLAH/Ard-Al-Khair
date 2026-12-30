output "environnement" {
  value = local.env
}

output "url_adminer" {
  value = module.base_donnees.url_adminer
}

output "reseau" {
  value = docker_network.reseau.name
}

output "url_frontend" {
  value = "http://localhost:4200"
}
