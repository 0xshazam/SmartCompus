terraform {
  required_version = ">= 1.10, < 2.0"

  backend "local" {}

  required_providers {
    kubernetes = {
      source  = "hashicorp/kubernetes"
      version = "~> 2.38.0"
    }
  }
}

variable "kubeconfig" {
  type = string
}

variable "context" {
  type    = string
  default = "smartcampus-release"
}

provider "kubernetes" {
  config_path    = var.kubeconfig
  config_context = var.context
}

resource "kubernetes_namespace_v1" "smartcampus" {
  metadata {
    name = "smartcampus"
  }
}

resource "kubernetes_persistent_volume_claim_v1" "mysql" {
  metadata {
    name      = "smartcampus-mysql"
    namespace = kubernetes_namespace_v1.smartcampus.metadata[0].name
  }

  spec {
    storage_class_name = "standard"
    access_modes       = ["ReadWriteOnce"]

    resources {
      requests = {
        storage = "1Gi"
      }
    }
  }

  lifecycle {
    prevent_destroy = true
  }
}

output "namespace" {
  value = kubernetes_namespace_v1.smartcampus.metadata[0].name
}

output "mysql_claim" {
  value = kubernetes_persistent_volume_claim_v1.mysql.metadata[0].name
}
