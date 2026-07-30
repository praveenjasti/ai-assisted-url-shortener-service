output "alb_dns_name" {
  description = "ALB DNS name"
  value       = module.alb.alb_dns_name
}

output "ecr_repository_url" {
  description = "ECR repository URL"
  value       = module.ecr.repository_url
}

output "ecs_cluster_name" {
  description = "ECS cluster name"
  value       = module.ecs_service.cluster_name
}

output "ecs_service_name" {
  description = "ECS service name"
  value       = module.ecs_service.service_name
}

output "db_endpoint" {
  description = "RDS endpoint"
  value       = module.rds.endpoint
}

output "db_master_secret_arn" {
  description = "Secrets Manager ARN containing the RDS master password"
  value       = module.rds.master_user_secret_arn
}
