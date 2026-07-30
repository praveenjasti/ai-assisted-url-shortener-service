variable "aws_region" {
  description = "AWS region"
  type        = string
}

variable "application_name" {
  description = "Application name"
  type        = string
  default     = "url-shortener"
}

variable "image_tag" {
  description = "Container image tag"
  type        = string
  default     = "latest"
}

variable "container_secret_arns" {
  description = "Additional secret environment variables"
  type        = map(string)
  default     = {}
}

variable "container_environment" {
  description = "Additional non-sensitive environment variables"
  type        = map(string)
  default     = {}
}
