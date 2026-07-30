output "endpoint" {
  description = "RDS endpoint"
  value       = aws_db_instance.this.address
}

output "port" {
  description = "RDS port"
  value       = aws_db_instance.this.port
}

output "database_name" {
  description = "RDS database name"
  value       = aws_db_instance.this.db_name
}

output "master_username" {
  description = "RDS master username"
  value       = aws_db_instance.this.username
}

output "master_user_secret_arn" {
  description = "Secrets Manager ARN for RDS managed master password"
  value       = aws_db_instance.this.master_user_secret[0].secret_arn
}
