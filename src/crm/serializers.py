from rest_framework import serializers

from src.libs.corporate import AUDIT_FIELDS, CorporateSerializer, LiveRelatedField
from src.libs.permissions import get_permissions_for_user
from src.user.models import User

from .models import (
    Client,
    Company,
    CompanyCategory,
    CompanyLicence,
    CompanyLocation,
    CompanyNote,
    CompanyStakeholder,
    District,
)


class DistrictSerializer(serializers.ModelSerializer):
    class Meta:
        model = District
        fields = ("id", "name")


class StaffBriefSerializer(serializers.ModelSerializer):
    class Meta:
        model = User
        fields: tuple[str, ...] = ("id", "full_name", "email")


class RelationshipOwnerSerializer(StaffBriefSerializer):
    class Meta(StaffBriefSerializer.Meta):
        fields = (
            *StaffBriefSerializer.Meta.fields,
            "username",
            "first_name",
            "middle_name",
            "last_name",
        )


class ClientBriefSerializer(serializers.ModelSerializer):
    class Meta:
        model = Client
        fields = ("id", "full_name")


class ClientSerializer(CorporateSerializer):
    can_delete = serializers.BooleanField(read_only=True, default=True)
    district_id = LiveRelatedField(
        source="district", queryset=District.objects.all(), required=False, allow_null=True
    )
    district = DistrictSerializer(read_only=True)
    relationship_owner_id = LiveRelatedField(
        source="relationship_owner", queryset=User.objects.all(), required=False, allow_null=True
    )
    relationship_owner = RelationshipOwnerSerializer(read_only=True)

    class Meta:
        model = Client
        fields = (
            *AUDIT_FIELDS,
            "full_name",
            "can_delete",
            "citizenship_no",
            "phone",
            "email",
            "district_id",
            "district",
            "address",
            "status",
            "relationship_owner_id",
            "relationship_owner",
        )
        read_only_fields = AUDIT_FIELDS


class CompanyCategorySerializer(CorporateSerializer):
    can_delete = serializers.BooleanField(read_only=True, default=True)

    class Meta:
        model = CompanyCategory
        fields = (*AUDIT_FIELDS, "name", "can_delete")
        read_only_fields = AUDIT_FIELDS

    def validate_name(self, name):
        matches = CompanyCategory.objects.filter(name__iexact=name, is_archived=False)
        if self.instance:
            matches = matches.exclude(pk=self.instance.pk)
        if matches.exists():
            raise serializers.ValidationError("A company category with this name already exists.")
        return name


class CompanyListSerializer(serializers.ModelSerializer):
    category_id = serializers.IntegerField(read_only=True, allow_null=True)
    category_name = serializers.CharField(source="category.name", read_only=True, default=None)
    can_delete = serializers.BooleanField(read_only=True)
    owner_id = serializers.IntegerField(read_only=True)
    owner_name = serializers.CharField(source="owner.full_name", read_only=True)

    class Meta:
        model = Company
        fields = (
            "id",
            "can_delete",
            "owner_id",
            "owner_name",
            "registered_name",
            "company_type",
            "category_id",
            "category_name",
            "registration_no",
            "pan",
            "vat",
            "company_status",
            "fiscal_year_end",
            "incorporation_date",
            "website_url",
            "updated_at",
        )


class CompanySerializer(CorporateSerializer):
    category_id = LiveRelatedField(
        source="category", queryset=CompanyCategory.objects.all(), required=False, allow_null=True
    )
    category_name = serializers.CharField(source="category.name", read_only=True, default=None)
    can_delete = serializers.BooleanField(read_only=True, default=True)
    owner_id = LiveRelatedField(source="owner", queryset=Client.objects.all())
    owner_name = serializers.CharField(source="owner.full_name", read_only=True)

    class Meta:
        model = Company
        fields: tuple[str, ...] = (
            *AUDIT_FIELDS,
            "category_id",
            "category_name",
            "can_delete",
            "owner_id",
            "owner_name",
            "registered_name",
            "company_type",
            "registration_no",
            "pan",
            "vat",
            "fiscal_year_end",
            "incorporation_date",
            "website_url",
            "office_phone",
            "whatsapp",
            "email",
            "contact_person",
            "registering_authority",
            "registering_office",
            "registration_date_bs",
            "company_status",
            "last_fy_audited",
            "last_annual_return_filed",
            "paid_up_capital",
            "currency",
            "turnover_band",
            "employee_band",
            "social_security_registered",
            "facebook_page_url",
            "logo_url",
            "brand_colors",
        )
        read_only_fields = (*AUDIT_FIELDS, "owner_name")


class CompanyChildSerializer(CorporateSerializer):
    company_id = LiveRelatedField(source="company", queryset=Company.objects.all())

    def validate(self, attrs):
        if self.instance and "company" in attrs and attrs["company"].pk != self.instance.company_id:
            raise serializers.ValidationError(
                {"company_id": "A company's record cannot be moved to another company."}
            )
        return super().validate(attrs)


class CompanyLocationSerializer(CompanyChildSerializer):
    district_id = LiveRelatedField(
        source="district", queryset=District.objects.all(), required=False, allow_null=True
    )
    district = DistrictSerializer(read_only=True)

    class Meta:
        model = CompanyLocation
        fields = (
            *AUDIT_FIELDS,
            "company_id",
            "province",
            "district_id",
            "district",
            "municipality_ward",
            "sector",
            "is_primary",
        )
        read_only_fields = AUDIT_FIELDS


class CompanyLicenceSerializer(CompanyChildSerializer):
    class Meta:
        model = CompanyLicence
        fields = (*AUDIT_FIELDS, "company_id", "name", "number", "expiry_date_bs")
        read_only_fields = AUDIT_FIELDS
        validators = ()


class CompanyStakeholderSerializer(CompanyChildSerializer):
    client_id = LiveRelatedField(source="client", queryset=Client.objects.all())
    client = ClientBriefSerializer(read_only=True)

    class Meta:
        model = CompanyStakeholder
        fields = (*AUDIT_FIELDS, "company_id", "client_id", "client", "role")
        read_only_fields = AUDIT_FIELDS
        validators = ()


class CompanyNoteSerializer(CompanyChildSerializer):
    author = StaffBriefSerializer(source="created_by", read_only=True)

    class Meta:
        model = CompanyNote
        fields = (*AUDIT_FIELDS, "company_id", "content", "author")
        read_only_fields = AUDIT_FIELDS


class CompanyProfileSerializer(CompanySerializer):
    locations = CompanyLocationSerializer(many=True, read_only=True, source="live_locations")
    licences = CompanyLicenceSerializer(many=True, read_only=True, source="live_licences")
    stakeholders = CompanyStakeholderSerializer(
        many=True, read_only=True, source="live_stakeholders"
    )
    notes = CompanyNoteSerializer(many=True, read_only=True, source="live_notes")

    class Meta(CompanySerializer.Meta):
        fields = (*CompanySerializer.Meta.fields, "locations", "licences", "stakeholders", "notes")

    def to_representation(self, instance):
        data = super().to_representation(instance)
        user = self.context["request"].user
        if not user.is_superuser:
            permissions = get_permissions_for_user(user)
            for field, resource in {
                "locations": "company_location",
                "licences": "company_licence",
                "stakeholders": "company_stakeholder",
                "notes": "company_note",
            }.items():
                if f"view_{resource}" not in permissions:
                    data.pop(field, None)
        return data
