# Terraform AWS Deployment (ECS Fargate)

This Terraform stack deploys the Spring Boot URL shortener to AWS with:

- ECS Fargate service behind an internet-facing ALB
- ECR repository for container images
- PostgreSQL on RDS (encrypted, managed master password in Secrets Manager)
- CloudWatch log group for ECS app logs
- ECS service auto scaling by CPU and memory
- Separate `dev` and `prod` environment stacks
- Remote state support via S3 backend + DynamoDB lock table

## Structure

- `modules/` reusable modules:
  - `network`
  - `security`
  - `ecr`
  - `alb`
  - `rds`
  - `ecs_service`
  - `app_stack` (composition module)
- `environments/dev`
- `environments/prod`

## Remote State

Each environment contains:

- `backend.tf` with partial backend config
- `backend.hcl.example` with required backend keys

Initialize with a real backend config file:

```bash
cd infrastructure/terraform/environments/dev
terraform init -backend-config=backend.hcl
```

## Deploy

```bash
terraform plan -var-file=terraform.tfvars
terraform apply -var-file=terraform.tfvars
```

## Secrets

- No DB password is hardcoded.
- RDS uses `manage_master_user_password = true`.
- ECS reads `DB_PASSWORD` from the generated Secrets Manager ARN.
- Additional app secrets can be provided through `container_secret_arns` in `terraform.tfvars`.
