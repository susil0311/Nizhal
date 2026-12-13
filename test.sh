set -eu
out=$(mktemp -d)
javac -d "$out" app/src/main/java/moe/susil/nizhal/Solar.java app/src/main/java/moe/susil/nizhal/Places.java Check.java PlaceCheck.java
java -ea -cp "$out" moe.susil.nizhal.Check
java -ea -cp "$out" moe.susil.nizhal.PlaceCheck
