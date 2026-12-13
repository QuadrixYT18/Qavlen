package com.example.qavlen.storage;

import com.mongodb.client.model.Filters;
import com.mongodb.client.model.Sorts;
import com.mongodb.client.model.Updates;
import de.quadrixyt.qavlen.storage.mongodb.MongoSettings;
import de.quadrixyt.qavlen.storage.mongodb.MongoStorage;
import org.bson.BsonDocument;

public final class MongoExample {
    private MongoExample() {}

    public static void main(String[] args) {
        String uri = System.getenv().getOrDefault("MONGODB_URI", "mongodb://localhost:27017");
        var settings = MongoSettings.builder().uri(uri).database("qavlen").build();
        try (var mongo = MongoStorage.connect(settings)) {
            var players = mongo.collection("players", BsonDocument.class);
            players.findOneAndUpdate(Filters.eq("uuid", "demo"), Updates.set("score", 12), true);
            var topPlayers = players.page(
                Filters.gte("score", 10),
                Sorts.descending("score", "uuid"),
                0,
                10
            );
            System.out.println("Matching players: " + topPlayers.size());
        }
    }
}
