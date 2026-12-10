import com.healthmarketscience.jackcess.Column;
import com.healthmarketscience.jackcess.Database;
import com.healthmarketscience.jackcess.DatabaseBuilder;
import com.healthmarketscience.jackcess.Row;
import com.healthmarketscience.jackcess.Table;
import jamiebalfour.zpe.plugin.NativePlugin;
import jamiebalfour.zpe.plugin.ObjectHandle;
import jamiebalfour.zpe.plugin.PluginDescriptor;
import jamiebalfour.zpe.plugin.PluginInfo;
import jamiebalfour.zpe.plugin.Value;

import java.io.File;
import java.io.IOException;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicLong;

/** Microsoft Access database reader implemented against ZPE's Java plugin SDK. */
public final class AccdbSdkPlugin implements NativePlugin {
  private final AtomicLong next = new AtomicLong(1);
  private final Map<Long, Object> objects = new ConcurrentHashMap<>();
  private final PluginDescriptor descriptor = createDescriptor();

  @Override public PluginInfo info() { return new PluginInfo("libACCDB", "1.0", "", PluginInfo.FUNCTIONS | PluginInfo.OBJECTS); }
  @Override public PluginDescriptor descriptor() { return descriptor; }

  @Override public Value invoke(String function, List<Value> arguments) {
    if (!"open_access_file".equals(function)) throw new IllegalArgumentException("Unknown function: " + function);
    File file = new File(String.valueOf(arguments.get(0).value()));
    if (!file.isFile()) return Value.bool(false);
    try {
      return handle(DatabaseBuilder.open(file));
    } catch (IOException exception) {
      return Value.bool(false);
    }
  }

  @Override public Value method(ObjectHandle handle, String type, String method, List<Value> arguments) {
    Object object = object(handle);
    if (object instanceof Database) {
      Database database = (Database) object;
      if ("get_tables".equals(method)) {
        List<Value> result = new ArrayList<>();
        try {
          for (String name : database.getTableNames()) result.add(Value.string(name));
        } catch (IOException exception) {
          return Value.list(result);
        }
        return Value.list(result);
      }
      if ("get_table".equals(method)) {
        try {
          return handle(database.getTable(string(arguments, 0)));
        } catch (IOException exception) {
          return Value.bool(false);
        }
      }
    } else if (object instanceof Table) {
      Table table = (Table) object;
      if ("get_field_names".equals(method)) {
        List<Value> result = new ArrayList<>();
        for (Column column : table.getColumns()) result.add(Value.string(column.getName()));
        return Value.list(result);
      }
      if ("get_rows".equals(method)) {
        List<Value> result = new ArrayList<>();
        for (Row row : table) result.add(handle(row));
        return Value.list(result);
      }
    } else if (object instanceof Row && "get_column".equals(method)) {
      Object value = ((Row) object).get(string(arguments, 0));
      return Value.string(value == null ? "" : value.toString());
    }
    throw new IllegalArgumentException("Unknown method '" + method + "' on " + type + ".");
  }

  @Override public void release(ObjectHandle handle, String type) {
    Object object = objects.remove(handle.value());
    if (object instanceof Database) {
      try { ((Database) object).close(); } catch (IOException ignored) { }
    }
  }

  private Value handle(Object object) {
    long id = next.getAndIncrement();
    objects.put(id, object);
    return Value.object(new ObjectHandle(id));
  }

  private Object object(ObjectHandle handle) {
    Object object = objects.get(handle.value());
    if (object == null) throw new IllegalStateException("Unknown object handle.");
    return object;
  }

  private static String string(List<Value> values, int index) { return String.valueOf(values.get(index).value()); }

  private static PluginDescriptor createDescriptor() {
    List<PluginDescriptor.Method> database = List.of(
        new PluginDescriptor.Method("get_tables", List.of(), "list"),
        new PluginDescriptor.Method("get_table", List.of(new PluginDescriptor.Parameter("table_name", "string", false)), "object"));
    List<PluginDescriptor.Method> table = List.of(
        new PluginDescriptor.Method("get_rows", List.of(), "list"),
        new PluginDescriptor.Method("get_field_names", List.of(), "list"));
    List<PluginDescriptor.Method> row = List.of(
        new PluginDescriptor.Method("get_column", List.of(new PluginDescriptor.Parameter("column_name", "string", false)), "string"));
    return PluginDescriptor.builder("libACCDB", "1.0")
        .capabilities(PluginInfo.FUNCTIONS | PluginInfo.OBJECTS)
        .function(new PluginDescriptor.Function("open_access_file", List.of(new PluginDescriptor.Parameter("path", "string", false)), "object"))
        .object(new PluginDescriptor.ObjectType("accdb", List.of(), List.of(), database))
        .object(new PluginDescriptor.ObjectType("MSAccessTable", List.of(), List.of(), table))
        .object(new PluginDescriptor.ObjectType("MSAccessRow", List.of(), List.of(), row))
        .build();
  }
}
