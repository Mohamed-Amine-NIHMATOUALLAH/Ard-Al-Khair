variable "prefixe" {
  type = string
}

variable "reseau" {
  type = string
}

variable "mot_de_passe" {
  type      = string
  sensitive = true
}

variable "port_adminer" {
  type = number
}
