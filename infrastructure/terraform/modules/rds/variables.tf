variable "name_prefix" {
  description = "Resource name prefix"
  type        = string
}

variable "private_subnet_ids" {
  description = "Private subnet IDs for DB subnet group"
  type        = list(string)
}

variable "rds_security_group_id" {
  description = "RDS security group ID"
  type        = string
}

variable "engine_version" {
  description = "PostgreSQL engine version"
  type        = string
  default     = "16.3"
}

variable "instance_class" {
  description = "RDS instance class"
  type        = string
}

variable "allocated_storage" {
  description = "RDS allocated storage in GB"
  type        = number
}

variable "db_name" {
  description = "Database name"
  type        = string
}

variable "db_username" {
  description = "Master username"
  type        = string
}

variable "multi_az" {
  description = "Whether to deploy Multi-AZ RDS"
  type        = bool
}

variable "backup_retention_days" {
  description = "RDS automated backup retention days"
  type        = number
}

variable "backup_window" {
  description = "Preferred backup window (UTC)"
  type        = string
}

variable "maintenance_window" {
  description = "Preferred maintenance window (UTC)"
  type        = string
}

variable "deletion_protection" {
  description = "Enable deletion protection"
  type        = bool
}

variable "skip_final_snapshot" {
  description = "Skip final snapshot on deletion"
  type        = bool
}

variable "tags" {
  description = "Tags to apply to resources"
  type        = map(string)
  default     = {}
}
