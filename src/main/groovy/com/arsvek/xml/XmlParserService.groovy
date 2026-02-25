package com.arsvek.xml

import groovy.xml.XmlSlurper
import groovy.xml.slurpersupport.GPathResult

import javax.xml.parsers.SAXParserFactory

class XmlParserService {

    private final GPathResult root

    XmlParserService(String url) {
        def factory = SAXParserFactory.newInstance()
        factory.setValidating(false)
        factory.setFeature("http://xml.org/sax/features/validation", false)
        factory.setFeature("http://apache.org/xml/features/nonvalidating/load-external-dtd", false)
        factory.setFeature("http://xml.org/sax/features/external-general-entities", false)
        factory.setFeature("http://xml.org/sax/features/external-parameter-entities", false)

        def slurper = new XmlSlurper(factory.newSAXParser())
        this.root = slurper.parse(url)
    }

    List<String> getTableNames() {
        return root.shop.children()
                .findAll { it.children().size() > 0 }
                .collect { it.name() }
    }

    List<String> getColumnNames(String tableName) {
        def columns = [] as LinkedHashSet

        def items = root.shop."$tableName".children()
        items.each { item ->
            item.attributes().keySet().each { columns.add(it.toString()) }
            item.children().each { child ->
                if (child.name() == 'param') {
                    def paramName = child.@name.toString().trim()
                    if (paramName) columns.add(sanitize(paramName))
                } else {
                    columns.add(child.name())
                }
            }
        }

        return columns.toList()
    }

    List<Map<String, String>> getTableData(String tableName) {
        def result = []
        def items = root.shop."$tableName".children()

        items.each { item ->
            def row = [:]

            item.attributes().each { k, v ->
                row[k.toString()] = v.toString().trim()
            }

            item.children().each { child ->
                if (child.name() == 'param') {
                    def paramName = child.@name.toString().trim()
                    if (paramName) row[sanitize(paramName)] = child.text().trim()
                } else {
                    row[child.name()] = child.text().trim()
                }
            }

            result.add(row)
        }

        return result
    }

    boolean isColumnId(String tableName, String columnName) {
        def values = getTableData(tableName)
                .collect { it[columnName] }
                .findAll { it != null && !it.isBlank() }

        return !values.isEmpty() && values.size() == values.toSet().size()
    }

    static String sanitize(String name) {
        return name.toLowerCase()
                .replaceAll(/[^\p{L}\p{N}]/, '_')
                .replaceAll(/_+/, '_')
                .replaceAll(/^_|_$/, '')
    }
}
