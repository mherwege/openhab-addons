// Entries of a list on the NEEO remote

(function (input) {
  // openHAB runs this script for every request, so declare everything inside this function
  const { items } = require('openhab');

  const request = JSON.parse(input);

  // an entry with an action was selected
  if (request.action) {
    // do something here with the action, for example:
    // items.getItem('MyItem').sendCommand(request.action);
    return '';
  }

  // an entry with this browse identifier was selected, return the entries of that level
  if (request.browse === 'more') {
    return JSON.stringify({
      title: 'Second level',
      items: [
        { title: 'Third entry', action: 'ACTION3', uiAction: 'goToRoot' }
      ]
    });
  }

  // the first level
  return JSON.stringify({
    title: 'First level',
    items: [
      { title: 'First entry', label: 'Second line', action: 'ACTION1', uiAction: 'close' },
      { title: 'Second entry', action: 'ACTION2' },
      { title: 'More', browse: 'more' }
    ]
  });
})(input);
