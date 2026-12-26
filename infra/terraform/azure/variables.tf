variable "location" {
  type    = string
  default = "spaincentral"
}

variable "rg_name" {
  type    = string
  default = "rg-smartcampus"
}

variable "prefix" {
  type    = string
  default = "smartcampus"
}

variable "vm_size" {
  type    = string
  default = "Standard_B2s_v2"
}

variable "dns_label" {
  type = string
}

variable "admin_username" {
  type    = string
  default = "scdeploy"
}

variable "ssh_public_key" {
  type = string
}

variable "admin_source_cidr" {
  type = string

  validation {
    condition     = can(cidrnetmask(var.admin_source_cidr)) && endswith(var.admin_source_cidr, "/32")
    error_message = "Use the Jenkins public IPv4 address with a /32 mask."
  }
}
