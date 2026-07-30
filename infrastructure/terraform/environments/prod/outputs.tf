output "alb_dns_name" {
  description = "ALB DNS for prod environment"
  value       = module.app_stack.alb_dns_name
}

output "ecr_repository_url" {
  description = "ECR repository URL"
  value       = module.app_stack.ecr_repository_url
}

output "db_master_secret_arn" {
  description = "Secrets Manager ARN that stores DB password"
  value       = module.app_stack.db_master_secret_arn
}
