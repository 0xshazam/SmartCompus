resource "docker_network" "smartcampus_delivery" {
  name   = "${local.prefix}-delivery-net"
  driver = "bridge"

  labels {
    label = "project"
    value = "smartcampus"
  }

  labels {
    label = "managed-by"
    value = "terraform"
  }

  labels {
    label = "environment"
    value = var.environment
  }
}