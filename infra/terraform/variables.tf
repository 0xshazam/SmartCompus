variable "environment" {
  type    = string
  default = "dev"
}

variable "naming" {
  type    = string
  default = "smartcampus"
}
variable "docker_host" {
  description = "Docker daemon endpoint"
  type        = string
  default     = "npipe:////.//pipe//docker_engine"
}
