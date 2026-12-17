package io.github.bugraisin.sentmonitor.server;

import com.fasterxml.jackson.databind.*;
import com.mongodb.client.MongoCollection;
import com.mongodb.client.model.ReplaceOptions;
import org.bson.Document;
import java.nio.file.*;
import java.io.IOException;
import java.util.*;

final class Integrations {
    record Route(String sensor, String protocol, String host, Integer port, String topic) {}
    record Profile(String environment, String service, int heartbeatSeconds, int dataSeconds,
                   String brokers, String group, String sharedTopic, List<Route> routes) {
        Set<String> topics() {
            Set<String> names = new LinkedHashSet<>();
            if (routes.isEmpty() && !sharedTopic.isEmpty()) names.add(sharedTopic);
            for (Route r : routes) {
                String topic = r.topic().isEmpty() ? sharedTopic : r.topic();
                if (!topic.isEmpty()) names.add(topic);
            }
            return names;
        }
        boolean matches(String env, String name) { return environment.equals(env) && service.equals(name); }
    }
    record Config(long revision, List<Profile> profiles) {}
    private final ObjectMapper mapper = new ObjectMapper();
    private final Path path;
    private final MongoCollection<Document> collection;
    private volatile Config config = new Config(0, List.of());

    Integrations(Path path, MongoCollection<Document> collection) throws IOException {
        this.path = path;
        this.collection = collection;
        if (collection != null) {
            Document doc = collection.find(new Document("_id","profiles")).first();
            if (doc != null) config = mapper.readValue(doc.getString("value"),Config.class);
        } else if (Files.exists(path)) config = mapper.readValue(path.toFile(),Config.class);
    }

    Config current() { return config; }

    synchronized Config save(Config request) throws IOException {
        if (request.revision() != config.revision()) throw new ConcurrentModificationException();
        require(request.profiles()!=null && request.profiles().size()<=64,"Up to 64 profiles are supported");
        Set<List<String>> ids = new HashSet<>();
        for (Profile p : request.profiles()) {
            validate(p);
            require(ids.add(List.of(p.environment(),p.service())),"Duplicate environment and service");
        }
        Config next = new Config(config.revision()+1,List.copyOf(request.profiles()));
        String json = mapper.writeValueAsString(next);
        if (collection == null) {
            Files.createDirectories(path.toAbsolutePath().getParent());
            Path tmp = path.resolveSibling(path.getFileName()+".tmp");
            Files.writeString(tmp,json);
            Files.move(tmp,path,StandardCopyOption.ATOMIC_MOVE,StandardCopyOption.REPLACE_EXISTING);
        } else {
            Document id = new Document("_id","profiles");
            collection.replaceOne(id,new Document(id).append("value",json),new ReplaceOptions().upsert(true));
        }
        return config = next;
    }

    private static void require(boolean check, String error) {
        if (!check) throw new IllegalArgumentException(error);
    }
    private static boolean name(String value) {
        return value!=null && value.matches("[A-Za-z0-9_.-]{1,128}");
    }
    private static boolean topic(String value) {
        return value!=null && value.matches("[A-Za-z0-9_.-]{0,249}") && !value.equals(".") && !value.equals("..");
    }
    static void validate(Profile p) {
        require(p!=null && name(p.service()) && name(p.environment()),"Enter service and environment IDs");
        require(p.heartbeatSeconds()>=10 && p.heartbeatSeconds()<=3600 && p.dataSeconds()>=1
                && p.dataSeconds()<=86400,"Invalid timeout");
        require(p.brokers()!=null && p.brokers().length()<=1024,"Invalid broker list");
        if (!p.brokers().isEmpty()) for (String broker : p.brokers().split(",",-1)) {
            require(broker.matches("[A-Za-z0-9.-]{1,253}:[0-9]{1,5}"),"Use comma-separated host:port brokers");
            int port = Integer.parseInt(broker.substring(broker.indexOf(':')+1));
            require(port>=1 && port<=65535,"Invalid broker port");
        }
        require(topic(p.sharedTopic()) && p.group()!=null && (p.group().isEmpty() || name(p.group())),"Invalid topic or group");
        require(p.routes()!=null && p.routes().size()<=128,"Up to 128 sensor rows are supported");
        Set<String> ids = new HashSet<>();
        for (Route r : p.routes()) {
            require(r!=null && name(r.sensor()) && ids.add(r.sensor()),"Every sensor needs a unique ID");
            require(topic(r.topic()),"Invalid sensor topic");
            require("TCP".equals(r.protocol()) || "UDP".equals(r.protocol()),"Choose TCP or UDP");
            require(r.host()!=null && ((r.host().isEmpty() && r.port()==null)
                    || (r.host().matches("[A-Za-z0-9.-]{1,253}") && r.port()!=null && r.port()>0 && r.port()<=65535)),
                    "Provide both a host and a port (1–65535), or leave both empty");
        }
    }
}
