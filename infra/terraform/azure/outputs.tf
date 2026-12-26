output "vm_name" {
  value = azurerm_linux_virtual_machine.smartcampus.name
}

output "vm_id" {
  value = azurerm_linux_virtual_machine.smartcampus.id
}

output "vm_ip" {
  value = azurerm_public_ip.smartcampus.ip_address
}

output "ssh_user" {
  value = azurerm_linux_virtual_machine.smartcampus.admin_username
}

output "hostname" {
  value = azurerm_public_ip.smartcampus.fqdn
}

output "app_url" {
  value = "https://${azurerm_public_ip.smartcampus.fqdn}"
}
