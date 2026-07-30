variable "name_prefix" {
  description = "Resource name prefix"
  type        = string
}

variable "vpc_id" {
  description = "VPC ID for target group"
  type        = string
}

variable "public_subnet_ids" {
  description = "Public subnet IDs for ALB"
  type        = list(string)
}

variable "alb_security_group_id" {
  description = "Security group for ALB"
  type        = string
}

variable "container_port" {
  description = "Application container port"
  type        = number
}

variable "health_check_path" {
  description = "ALB target group health check path"
  type        = string
}

variable "deletion_protection" {
  description = "Enable ALB deletion protection"
  type        = bool
  default     = true
}

variable "tags" {
  description = "Tags to apply to resources"
  type        = map(string)
  default     = {}
}
