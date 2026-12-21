output "front_name" {
  value = module.front.container_name
}

output "demo_name" {
  value = module.demo.container_name
}
output "delivery_network_name" {
  description = "Docker network used by SmartCampus delivery"
  value       = docker_network.smartcampus_delivery.name
}
