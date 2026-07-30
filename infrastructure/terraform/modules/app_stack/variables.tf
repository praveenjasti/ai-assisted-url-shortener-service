variable "aws_region" {
  description = "AWS region for deployment"
  type        = string
}

variable "application_name" {
  description = "Application name"
  type        = string
}

variable "environment" {
  description = "Environment name (dev/prod)"
  type        = string
}

variable "name_prefix" {
  description = "Resource naming prefix"
  type        = string
}

variable "vpc_cidr" {
  description = "VPC CIDR block"
  type        = string
}

variable "az_count" {
  description = "AZ count"
  type        = number
}

variable "alb_ingress_cidrs" {
  description = "ALB ingress CIDRs"
  type        = list(string)
}

variable "container_port" {
  description = "Container port"
  type        = number
}

variable "alb_health_check_path" {
  description = "ALB health check path"
  type        = string
}

variable "ecr_repository_name" {
  description = "ECR repository name"
  type        = string
}

variable "ecr_image_tag_mutability" {
  description = "ECR image tag mutability"
  type        = string
}

variable "ecr_untagged_expire_days" {
  description = "Untagged image retention in days"
  type        = number
}

variable "image_tag" {
  description = "Container image tag"
  type        = string
}

variable "ecs_task_cpu" {
  description = "Task CPU units"
  type        = number
}

variable "ecs_task_memory" {
  description = "Task memory in MiB"
  type        = number
}

variable "ecs_desired_count" {
  description = "Desired ECS task count"
  type        = number
}

variable "ecs_min_count" {
  description = "Minimum ECS task count"
  type        = number
}

variable "ecs_max_count" {
  description = "Maximum ECS task count"
  type        = number
}

variable "ecs_cpu_target_utilization" {
  description = "CPU target utilization percentage"
  type        = number
}

variable "ecs_memory_target_utilization" {
  description = "Memory target utilization percentage"
  type        = number
}

variable "db_engine_version" {
  description = "PostgreSQL engine version"
  type        = string
}

variable "db_instance_class" {
  description = "RDS instance class"
  type        = string
}

variable "db_allocated_storage" {
  description = "Allocated storage in GB"
  type        = number
}

variable "db_name" {
  description = "Database name"
  type        = string
}

variable "db_username" {
  description = "Master database username"
  type        = string
}

variable "db_multi_az" {
  description = "Enable Multi-AZ for RDS"
  type        = bool
}

variable "db_backup_retention_days" {
  description = "RDS backup retention days"
  type        = number
}

variable "db_backup_window" {
  description = "RDS backup window"
  type        = string
}

variable "db_maintenance_window" {
  description = "RDS maintenance window"
  type        = string
}

variable "container_environment" {
  description = "Additional non-sensitive container env vars"
  type        = map(string)
  default     = {}
}

variable "container_secret_arns" {
  description = "Additional sensitive env vars, mapped from secret ARN"
  type        = map(string)
  default     = {}
}

variable "additional_secret_arns" {
  description = "Additional ARNs to allow execution role to read"
  type        = list(string)
  default     = []
}

variable "log_retention_days" {
  description = "CloudWatch log retention in days"
  type        = number
}

variable "tags" {
  description = "Additional tags"
  type        = map(string)
  default     = {}
}
