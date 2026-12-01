package com.vulnshop.controller;

import com.thoughtworks.xstream.XStream;
import com.thoughtworks.xstream.io.xml.DomDriver;
import com.vulnshop.model.Order;
import com.vulnshop.repository.Mappers;
import org.dom4j.Document;
import org.dom4j.io.SAXReader;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.web.bind.annotation.*;

import java.io.StringReader;
import java.util.List;

/**
 * Export / import XML des commandes.
 *  - XStream (1.4.5) reellement utilise : /export (toXML) et /import (fromXML, VULN A08).
 *  - dom4j (2.1.1) reellement utilise : /parse (SAXReader, VULN XXE).
 */
@RestController
@RequestMapping("/api/orders/xml")
public class OrderXmlController {

    private final JdbcTemplate jdbc;

    public OrderXmlController(JdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    private XStream xstream() {
        XStream x = new XStream(new DomDriver());   // VULN : aucune liste blanche de types
        x.alias("order", Order.class);
        return x;
    }

    // Pas de restriction "produces" : on sert le XML quel que soit l'en-tête Accept du client
    // (sinon un client qui n'accepte pas application/xml recevait une erreur de negociation).
    @GetMapping("/export")
    public ResponseEntity<String> export() {
        String xml;
        try {
            List<Order> orders = jdbc.query("SELECT * FROM orders", Mappers.ORDER);
            xml = xstream().toXML(orders);           // XStream 1.4.5 (A08) reellement utilise
        } catch (Throwable t) {
            // XStream 1.4.5 peut echouer a s'initialiser sous un JDK recent : on evite le 500.
            xml = "<error>Export XStream indisponible: " + t.getClass().getSimpleName() + "</error>";
        }
        return ResponseEntity.ok().contentType(MediaType.APPLICATION_XML).body(xml);
    }

    @PostMapping(value = "/import", consumes = MediaType.APPLICATION_XML_VALUE)
    public String importXml(@RequestBody String xml) {
        Object o = xstream().fromXML(xml);          // VULN : deserialisation XStream
        return "Importe : " + o;
    }

    @PostMapping(value = "/parse", consumes = MediaType.TEXT_PLAIN_VALUE)
    public String parse(@RequestBody String xml) throws Exception {
        SAXReader reader = new SAXReader();          // VULN XXE : entites externes activees
        Document doc = reader.read(new StringReader(xml));
        return "Racine : " + doc.getRootElement().getName();
    }
}
