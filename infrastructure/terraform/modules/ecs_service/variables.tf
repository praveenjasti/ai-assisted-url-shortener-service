variable "name_prefix" {
  description = "Resource name prefix"
  type        = string
}

variable "aws_region" {
  description = "AWS region for logging"
  type        = string
}

variable "private_subnet_ids" {
  description = "Private subnet IDs for ECS tasks"
  type        = list(string)
}

variable "ecs_security_group_id" {
  description = "Security group ID for ECS tasks"
  type        = string
}

variable "target_group_arn" {
  description = "ALB target group ARN"
  type        = string
}

variable "ecr_repository_url" {
  description = "ECR repository URL"
  type        = string
}

variable "image_tag" {
  description = "Container image tag"
  type        = string
}

variable "task_cpu" {
  description = "CPU units for task definition"
  type        = number
}

variable "task_memory" {
  description = "Memory (MiB) for task definition"
  type        = number
}

variable "container_port" {
  description = "Application container port"
  type        = number
}

variable "desired_count" {
  description = "Desired ECS service task count"
  type        = number
}

variable "min_count" {
  description = "Minimum ECS service task count"
  type        = number
}

variable "max_count" {
  description = "Maximum ECS service task count"
  type        = number
}

variable "cpu_target_utilization" {
  description = "Target CPU utilization percentage for autoscaling"
  type        = number
}

variable "memory_target_utilization" {
  description = "Target memory utilization percentage for autoscaling"
  type        = number
}

variable "spring_profile" {
  description = "Spring profile to activate"
  type        = string
}

variable "db_endpoint" {
  description = "RDS endpoint hostname"
  type        = string
}

variable "db_port" {
  description = "RDS endpoint port"
  type        = number
}

variable "db_name" {
  description = "Database name"
  type        = string
}

variable "db_username" {
  description = "Database username"
  type        = string
}

variable "db_password_secret_arn" {
  description = "Secrets Manager ARN that stores DB password"
  type        = string
  default     = ""
}

variable "container_environment" {
  description = "Additional plain-text environment variables"
  type        = map(string)
  default     = {}
}

variable "container_secret_arns" {
  description = "Additional secret environment variables (name => ARN)"
  type        = map(string)
  default     = {}
}

variable "additional_secret_arns" {
  description = "Additional secret ARNs for execution role access"
  type        = list(string)
  default     = []
}

variable "log_retention_days" {
  description = "CloudWatch Logs retention period in days"
  type        = number
  default     = 30
}

variable "tags" {
  description = "Tags to apply to resources"
  type        = map(string)
  default     = {}
}
