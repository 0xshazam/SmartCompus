resource "azurerm_virtual_network" "smartcampus" {
  name                = "vnet-${var.prefix}"
  resource_group_name = var.rg_name
  location            = var.location
  address_space       = ["10.61.0.0/16"]
}

resource "azurerm_subnet" "smartcampus" {
  name                 = "app"
  resource_group_name  = var.rg_name
  virtual_network_name = azurerm_virtual_network.smartcampus.name
  address_prefixes     = ["10.61.1.0/24"]
}

resource "azurerm_public_ip" "smartcampus" {
  name                = "pip-${var.prefix}"
  resource_group_name = var.rg_name
  location            = var.location
  allocation_method   = "Static"
  sku                 = "Standard"
  domain_name_label   = var.dns_label
}

resource "azurerm_network_security_group" "smartcampus" {
  name                = "nsg-${var.prefix}"
  resource_group_name = var.rg_name
  location            = var.location

  security_rule {
    name                       = "AllowAnsibleSSH"
    priority                   = 100
    direction                  = "Inbound"
    access                     = "Allow"
    protocol                   = "Tcp"
    source_port_range          = "*"
    destination_port_range     = "22"
    source_address_prefix      = var.admin_source_cidr
    destination_address_prefix = "*"
  }

  security_rule {
    name                       = "AllowWeb"
    priority                   = 110
    direction                  = "Inbound"
    access                     = "Allow"
    protocol                   = "Tcp"
    source_port_range          = "*"
    destination_port_ranges    = ["80", "443"]
    source_address_prefix      = "Internet"
    destination_address_prefix = "*"
  }
}

resource "azurerm_network_interface" "smartcampus" {
  name                = "nic-${var.prefix}"
  resource_group_name = var.rg_name
  location            = var.location

  ip_configuration {
    name                          = "primary"
    subnet_id                     = azurerm_subnet.smartcampus.id
    private_ip_address_allocation = "Dynamic"
    public_ip_address_id          = azurerm_public_ip.smartcampus.id
  }
}

resource "azurerm_network_interface_security_group_association" "smartcampus" {
  network_interface_id      = azurerm_network_interface.smartcampus.id
  network_security_group_id = azurerm_network_security_group.smartcampus.id
}
