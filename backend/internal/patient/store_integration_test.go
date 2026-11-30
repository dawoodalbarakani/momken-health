package patient

import (
	"context"
	"database/sql"
	"fmt"
	"os"
	"testing"
	"time"

	_ "github.com/jackc/pgx/v5/stdlib"
)

func TestPostgresPatientProfileRoundTrip(t *testing.T) {
	url := os.Getenv("DATABASE_URL")
	if url == "" {
		t.Skip("DATABASE_URL is required for PostgreSQL integration test")
	}
	db, err := sql.Open("pgx", url)
	if err != nil {
		t.Fatal(err)
	}
	defer db.Close()
	ctx := context.Background()
	phone := fmt.Sprintf("+1555%07d", time.Now().UnixNano()%10000000)
	var id string
	if err := db.QueryRowContext(ctx, `INSERT INTO momken.users(phone_e164) VALUES($1) RETURNING id::text`, phone).Scan(&id); err != nil {
		t.Fatal(err)
	}
	defer db.ExecContext(ctx, `DELETE FROM momken.users WHERE id=$1`, id)
	height, weight := 172.5, 68.25
	want := Profile{UserID: id, FullName: "Integration Patient", DateOfBirth: "1992-08-17", Sex: "female", BloodType: "O+", HeightCM: &height, WeightKG: &weight, Allergies: "Pollen", Conditions: "Asthma"}
	store := SQLStore{DB: db}
	if _, err := store.Save(ctx, want); err != nil {
		t.Fatal(err)
	}
	got, err := store.Get(ctx, id)
	if err != nil {
		t.Fatal(err)
	}
	if got.UserID != id || got.FullName != want.FullName || got.DateOfBirth != want.DateOfBirth || got.Sex != want.Sex || got.HeightCM == nil || *got.HeightCM != height || got.WeightKG == nil || *got.WeightKG != weight || got.Allergies != want.Allergies || got.Conditions != want.Conditions {
		t.Fatalf("profile mismatch: %+v", got)
	}
}
