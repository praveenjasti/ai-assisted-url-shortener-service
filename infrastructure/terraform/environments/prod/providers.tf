provider "aws" {
  region = var.aws_region

  default_tags {
    tags = {
      Application = var.application_name
      Environment = "prod"
      ManagedBy   = "terraform"
    }
  }
}
